package com.ellifo.backend.service;

import static com.ellifo.backend.exception.ApiErrors.*;

import com.ellifo.backend.constants.AcademicPlannerType;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AcademicYearRequestDto;
import com.ellifo.backend.dto.AcademicYearListQueryDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AcademicYearService {
  private final AcademicYearRepository academicYearRepository;
  private final CurrentUserService currentUserService;
  private final ObjectMapper objectMapper;
  private final EntityManager entityManager;
  private final OrganizationRepository organizationRepository;
  private final StandardRepository standardRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final SubjectRepository subjectRepository;
  private final TeacherStandardSubjectRepository assignmentRepository;
  private final TimetableRepository timetableRepository;
  private final ExamRepository examRepository;
  private final StudentFeeRepository studentFeeRepository;
  private final AttendanceRepository attendanceRepository;
  private final AcademicPlannerRepository plannerRepository;

  public Optional<AcademicYear> findInOrganization(Integer id, Integer org) {
    return academicYearRepository.findByIdAndOrganization_Id(id, org);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> listByOrganization(Integer org, AcademicYearListQueryDto query) {
    var years = academicYearRepository.findFilteredAcademicYears(
        org, query.getStatus(), query.getStartDate(), query.getEndDate());
    return ApiResponseDto.success(years.stream().map(this::toAcademicYearResponse).toList())
        .withExtra("count", years.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> current(Integer org) {
    AcademicYear y = academicYearRepository
        .findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(org)
        .orElseThrow(
            () -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "No current academic year found"));
    return ApiResponseDto.success(toAcademicYearResponse(y));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer org, Integer id) {
    return ApiResponseDto.success(toAcademicYearResponse(requireActiveAcademicYear(org, id)));
  }

  @Transactional
  public ApiResponseDto<?> create(Integer org, Integer userId, AcademicYearRequestDto b) {
    String name = b.getName();
    if (academicYearRepository.existsByOrganization_IdAndNameAndActiveTrue(org, name))
      throw badRequestException("Academic year already exists");
    AcademicYear y = new AcademicYear();
    y.setOrganization(entityManager.getReference(com.ellifo.backend.entity.Organization.class, org));
    y.setCreatedBy(entityManager.getReference(com.ellifo.backend.entity.User.class, userId));
    fill(y, b);
    if (Boolean.TRUE.equals(b.getCurrent()))
      setCurrentInternal(org, y);
    return ApiResponseDto.success(
        "Academic year created successfully", toAcademicYearResponse(academicYearRepository.save(y)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer org, Integer id, AcademicYearRequestDto b) {
    AcademicYear y = requireActiveAcademicYear(org, id);
    String name = b.getName() != null ? b.getName() : y.getName();
    LocalDate start = b.getStartDate() != null ? b.getStartDate() : y.getStartDate(),
        end = b.getEndDate() != null ? b.getEndDate() : y.getEndDate();
    if (!name.equals(y.getName())
        && academicYearRepository.existsByOrganization_IdAndNameAndActiveTrue(org, name))
      throw badRequestException("Academic year already exists");
    if (b.getName() != null)
      y.setName(name);
    if (b.getStartDate() != null)
      y.setStartDate(start);
    if (b.getEndDate() != null)
      y.setEndDate(end);
    if (b.getStatus() != null)
      y.setStatus(b.getStatus());
    else if (b.getStartDate() != null || b.getEndDate() != null)
      y.setStatus(statusForDates(start, end));
    if (b.getExtraData() != null)
      y.setExtraData(convertJsonNodeToMap(b.getExtraData()));
    if (Boolean.TRUE.equals(b.getCurrent()))
      setCurrentInternal(org, y);
    return ApiResponseDto.success(
        "Academic year updated successfully", toAcademicYearResponse(academicYearRepository.save(y)));
  }

  @Transactional
  public ApiResponseDto<?> setCurrent(Integer org, Integer id) {
    AcademicYear y = requireActiveAcademicYear(org, id);
    if (y.getStatus() == AcademicYearStatus.Closed)
      throw badRequestException("Cannot set a closed academic year as current");
    setCurrentInternal(org, y);
    y.setCurrent(true);
    y.setActive(true);
    y.setStatus(AcademicYearStatus.Active);
    return ApiResponseDto.success(
        "Academic year set as current successfully", toAcademicYearResponse(academicYearRepository.save(y)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer org, Integer id, boolean permanent) {
    AcademicYear y = permanent ? requireAcademicYear(org, id) : requireActiveAcademicYear(org, id);
    if (y.isCurrent())
      throw badRequestException("Cannot delete the current academic year. Set another year as current first.");
    if (permanent) {
      if (!studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id).isEmpty()
          || !studentFeeRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id).isEmpty()
          || !standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id).isEmpty())
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Academic year contains related data; mark it closed instead");
      academicYearRepository.delete(y);
      return ApiResponseDto.success("Academic year permanently deleted", new com.ellifo.backend.dto.IdResponseDto(id));
    }
    y.setActive(false);
    y.setStatus(AcademicYearStatus.Closed);
    return ApiResponseDto.success(
        "Academic year deleted successfully", toAcademicYearResponse(academicYearRepository.save(y)));
  }

  @Transactional
  public ApiResponseDto<?> cloneNext(Integer org, Integer userId) {
    AcademicYear current = academicYearRepository
        .findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(org)
        .orElseThrow(() -> badRequestException("No current academic year found to clone from"));
    String[] years = current.getName().split("-");
    if (years.length != 2)
      throw badRequestException("Current academic year name must be in YYYY-YYYY format");
    int a, b;
    try {
      a = Integer.parseInt(years[0]) + 1;
      b = Integer.parseInt(years[1]) + 1;
    } catch (Exception e) {
      throw badRequestException("Current academic year name must be in YYYY-YYYY format");
    }
    String name = a + "-" + b;
    if (academicYearRepository.existsByOrganization_IdAndNameAndActiveTrue(org, name))
      throw badRequestException("Next academic year already exists");
    AcademicYear next = new AcademicYear();
    next.setOrganization(current.getOrganization());
    next.setName(name);
    next.setStartDate(current.getStartDate().plusYears(1));
    next.setEndDate(current.getEndDate().plusYears(1));
    next.setStatus(AcademicYearStatus.Upcoming);
    next.setCurrent(false);
    next.setActive(true);
    next.setCreatedBy(currentUserService.requireUser(userId));
    next.setExtraData(current.getExtraData());
    return ApiResponseDto.success(
        "Next academic year cloned successfully", toAcademicYearResponse(academicYearRepository.save(next)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> stats(Integer org, Integer id) {
    AcademicYear y = requireActiveAcademicYear(org, id);
    var standards = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
    var students = studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
    var subjects = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
    var assignments = assignmentRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
    var timetable = timetableRepository.findAllByOrganization_IdAndAcademicYear_IdAndSpecificDateBetween(
        org, id, y.getStartDate(), y.getEndDate());
    var exams = examRepository.findAllByOrganizationIdAndAcademicYearId(org, id);
    var fees = studentFeeRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
    var attendance = attendanceRepository
        .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            org, id, y.getStartDate(), y.getEndDate());
    Map<String, Object> counts = academicYearCounts(org, id, standards, students, subjects,
        assignments, timetable, exams, attendance);
    Map<String, Object> financials = academicYearFinancials(fees);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("academic_year", y.getName());
    data.put("periods", academicYearPeriod(y));
    data.put("counts", counts);
    data.put("financials", financials);
    return ApiResponseDto.success(data);
  }

  /** Combines the entity counts used by the academic year overview response. */
  private Map<String, Object> academicYearCounts(
      Integer organizationId,
      Integer academicYearId,
      List<Standard> standards,
      List<StudentStandard> students,
      List<Subject> subjects,
      List<TeacherStandardSubject> assignments,
      List<Timetable> timetable,
      List<Exam> exams,
      List<Attendance> attendance) {
    Map<String, Object> counts = new LinkedHashMap<>();
    counts.put("students", students.stream().map(s -> s.getStudent().getId()).distinct().count());
    counts.put("classes", standards.size());
    counts.put("subjects", subjects.size());
    counts.put("teacher_assignments", assignments.size());
    counts.put("timetable_periods", timetable.size());
    counts.put("exams", exams.size());
    counts.put(
        "attendance_days",
        attendance.stream().map(Attendance::getAttendanceDate).distinct().count());
    counts.put(
        "events",
        plannerRepository.countByOrganization_IdAndAcademicYear_IdAndType(
            organizationId, academicYearId, AcademicPlannerType.Event));
    counts.put(
        "holidays",
        plannerRepository.countByOrganization_IdAndAcademicYear_IdAndType(
            organizationId, academicYearId, AcademicPlannerType.Holiday));
    return counts;
  }

  /** Totals fee assignments without changing the stored fee records. */
  private Map<String, Object> academicYearFinancials(List<StudentFee> fees) {
    BigDecimal billed = fees.stream()
        .map(f -> f.getCustomAmount() == null ? f.getTotalAmount() : f.getCustomAmount())
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add),
        paid = fees.stream()
            .map(StudentFee::getPaidAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add),
        pending = fees.stream()
            .map(StudentFee::getBalanceAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    return Map.of(
        "total_fees", billed,
        "collected_fees", paid,
        "pending_fees", pending,
        "fee_records", fees.size());
  }

  /** Returns the selected academic year's date and lifecycle metadata. */
  private Map<String, Object> academicYearPeriod(AcademicYear academicYear) {
    return Map.of(
        "start_date", academicYear.getStartDate(),
        "end_date", academicYear.getEndDate(),
        "status", academicYear.getStatus().name(),
        "is_current", academicYear.isCurrent());
  }

  private void setCurrentInternal(Integer org, AcademicYear target) {
    for (AcademicYear y : academicYearRepository.findAllByOrganization_Id(org)) {
      y.setCurrent(y.getId().equals(target.getId()));
      if (y.isCurrent()) {
        y.setActive(true);
        y.setStatus(AcademicYearStatus.Active);
      } else if (y.getStatus() == AcademicYearStatus.Active)
        y.setStatus(AcademicYearStatus.Completed);
    }
    organizationRepository
        .findById(org)
        .ifPresent(
            o -> {
              o.setCurrentAcademicYear(target);
              organizationRepository.save(o);
            });
  }

  private AcademicYear requireAcademicYear(Integer org, Integer id) {
    return academicYearRepository
        .findByIdAndOrganization_Id(id, org)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found"));
  }

  private AcademicYear requireActiveAcademicYear(Integer org, Integer id) {
    AcademicYear year = requireAcademicYear(org, id);
    if (!year.isActive())
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
    return year;
  }

  private Map<String, Object> toAcademicYearResponse(AcademicYear y) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", y.getId());
    m.put("organization_id", y.getOrganization().getId());
    m.put("name", y.getName());
    m.put("start_date", y.getStartDate());
    m.put("end_date", y.getEndDate());
    m.put("is_current", y.isCurrent());
    m.put("status", y.getStatus().name());
    m.put("is_active", y.isActive());
    m.put("created_by", y.getCreatedBy() == null ? null : y.getCreatedBy().getId());
    m.put("extra_data", y.getExtraData());
    m.put("createdAt", y.getCreatedAt());
    m.put("updatedAt", y.getUpdatedAt());
    return m;
  }

  private void fill(AcademicYear y, AcademicYearRequestDto b) {
    y.setName(b.getName());
    y.setStartDate(b.getStartDate());
    y.setEndDate(b.getEndDate());
    y.setCurrent(Boolean.TRUE.equals(b.getCurrent()));
    y.setActive(true);
    y.setStatus(statusForDates(b.getStartDate(), b.getEndDate()));
    y.setExtraData(convertJsonNodeToMap(b.getExtraData()));
  }

  private AcademicYearStatus statusForDates(LocalDate startDate, LocalDate endDate) {
    LocalDate today = LocalDate.now();
    if (today.isBefore(startDate)) return AcademicYearStatus.Upcoming;
    if (today.isAfter(endDate)) return AcademicYearStatus.Completed;
    return AcademicYearStatus.Active;
  }

  private Map<String, Object> convertJsonNodeToMap(com.fasterxml.jackson.databind.JsonNode value) {
    return value == null || !value.isObject()
        ? null
        : objectMapper.convertValue(value, new com.fasterxml.jackson.core.type.TypeReference<>() {
        });
  }

}
