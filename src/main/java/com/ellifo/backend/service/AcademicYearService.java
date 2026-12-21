package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AcademicYearService {
    private final AcademicYearRepository academicYearRepository;
    private final CurrentUserService currentUserService;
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
    public ApiResponseDto<?> listByOrganization(Integer org, String status, String startDate, String endDate) {
        LocalDate from = startDate == null || startDate.isBlank() ? null : date(startDate);
        LocalDate to = endDate == null || endDate.isBlank() ? null : date(endDate);
        var years=academicYearRepository.findAllByOrganization_Id(org).stream()
                .filter(y -> status == null || status.isBlank() || y.getStatus().name().equalsIgnoreCase(status))
                .filter(y -> from == null || !y.getEndDate().isBefore(from))
                .filter(y -> to == null || !y.getStartDate().isAfter(to)).toList();
        return ApiResponseDto.success(years.stream().map(this::map).toList()).withExtra("count",years.size());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> current(Integer org) {
        AcademicYear y = academicYearRepository.findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No current academic year found"));
        return ApiResponseDto.success(map(y));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> get(Integer org, Integer id) {
        return ApiResponseDto.success(map(require(org, id)));
    }

    @Transactional
    public ApiResponseDto<?> create(Integer org, Integer userId, Map<String, Object> b) {
        String name = required(b, "name");
        LocalDate start = date(b.get("start_date")), end = date(b.get("end_date"));
        validate(name, start, end);
        if (academicYearRepository.existsByOrganization_IdAndName(org, name))
            throw bad("Academic year already exists");
        AcademicYear y = new AcademicYear();
        y.setOrganization(organizationRepository.findById(org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
        y.setCreatedBy(currentUserService.requireUser(userId));
        fill(y, b);
        if (bool(b.get("is_current")))
            setCurrentInternal(org, y);
        return ApiResponseDto.success("Academic year created successfully", map(academicYearRepository.save(y)));
    }

    @Transactional
    public ApiResponseDto<?> update(Integer org, Integer id, Map<String, Object> b) {
        AcademicYear y = require(org, id);
        String name = b.containsKey("name") ? required(b, "name") : y.getName();
        LocalDate start = b.containsKey("start_date") ? date(b.get("start_date")) : y.getStartDate(),
                end = b.containsKey("end_date") ? date(b.get("end_date")) : y.getEndDate();
        validate(name, start, end);
        if (!name.equals(y.getName()) && academicYearRepository.existsByOrganization_IdAndName(org, name))
            throw bad("Academic year already exists");
        if (b.containsKey("name"))
            y.setName(name);
        if (b.containsKey("start_date"))
            y.setStartDate(start);
        if (b.containsKey("end_date"))
            y.setEndDate(end);
        if (b.containsKey("status"))
            y.setStatus(status(b.get("status")));
        if (b.containsKey("extra_data"))
            y.setExtraData(object(b.get("extra_data")));
        if (bool(b.get("is_current")))
            setCurrentInternal(org, y);
        return ApiResponseDto.success("Academic year updated successfully", map(academicYearRepository.save(y)));
    }

    @Transactional
    public ApiResponseDto<?> setCurrent(Integer org, Integer id) {
        AcademicYear y = require(org, id);
        setCurrentInternal(org, y);
        y.setCurrent(true);
        y.setActive(true);
        y.setStatus(AcademicYearStatus.Active);
        return ApiResponseDto.success("Academic year set as current successfully", map(academicYearRepository.save(y)));
    }

    @Transactional
    public ApiResponseDto<?> delete(Integer org, Integer id, boolean permanent) {
        AcademicYear y = require(org, id);
        if (y.isCurrent())
            throw bad("Cannot delete the current academic year. Set another year as current first.");
        if (permanent) {
            if (!studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id).isEmpty()
                    || !studentFeeRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id).isEmpty()
                    || !standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id).isEmpty())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Academic year contains related data; mark it closed instead");
            academicYearRepository.delete(y);
            return ApiResponseDto.success("Academic year permanently deleted", Map.of("id", id));
        }
        y.setActive(false);
        y.setStatus(AcademicYearStatus.Closed);
        return ApiResponseDto.success("Academic year deleted successfully", map(academicYearRepository.save(y)));
    }

    @Transactional
    public ApiResponseDto<?> cloneNext(Integer org, Integer userId) {
        AcademicYear current = academicYearRepository.findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(org)
                .orElseThrow(() -> bad("No current academic year found to clone from"));
        String[] years = current.getName().split("-");
        if (years.length != 2)
            throw bad("Current academic year name must be in YYYY-YYYY format");
        int a, b;
        try {
            a = Integer.parseInt(years[0]) + 1;
            b = Integer.parseInt(years[1]) + 1;
        } catch (Exception e) {
            throw bad("Current academic year name must be in YYYY-YYYY format");
        }
        String name = a + "-" + b;
        if (academicYearRepository.existsByOrganization_IdAndName(org, name))
            throw bad("Next academic year already exists");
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
        return ApiResponseDto.success("Next academic year cloned successfully", map(academicYearRepository.save(next)));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> stats(Integer org, Integer id) {
        AcademicYear y = require(org, id);
        var standards = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
        var students = studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
        var subjects = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
        var assignments = assignmentRepository.findAllByOrganization_Id(org).stream()
                .filter(a -> a.getAcademicYear() != null && a.getAcademicYear().getId().equals(id)).toList();
        var timetable = timetableRepository.findAllByOrganization_IdAndAcademicYear_IdAndSpecificDateBetween(org, id,
                y.getStartDate(), y.getEndDate());
        var exams = examRepository.findAllByOrganizationIdAndAcademicYearId(org, id);
        var fees = studentFeeRepository.findAllByOrganization_IdAndAcademicYear_Id(org, id);
        var attendance = attendanceRepository
                .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(org, id,
                        y.getStartDate(), y.getEndDate());
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("students", students.stream().map(s -> s.getStudent().getId()).distinct().count());
        counts.put("classes", standards.size());
        counts.put("subjects", subjects.size());
        counts.put("teacher_assignments", assignments.size());
        counts.put("timetable_periods", timetable.size());
        counts.put("exams", exams.size());
        counts.put("attendance_days", attendance.stream().map(Attendance::getAttendanceDate).distinct().count());
        counts.put("events",
                plannerRepository.findScoped(org).stream().filter(
                        p -> Objects.equals(p.getAcademicYear() == null ? null : p.getAcademicYear().getId(), id)
                                && "Event".equals(p.getType()))
                        .count());
        counts.put("holidays",
                plannerRepository.findScoped(org).stream().filter(
                        p -> Objects.equals(p.getAcademicYear() == null ? null : p.getAcademicYear().getId(), id)
                                && "Holiday".equals(p.getType()))
                        .count());
        BigDecimal billed = fees.stream()
                .map(f -> f.getCustomAmount() == null ? f.getTotalAmount() : f.getCustomAmount())
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add),
                paid = fees.stream().map(StudentFee::getPaidAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO,
                        BigDecimal::add),
                pending = fees.stream().map(StudentFee::getBalanceAmount).filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("academic_year", y.getName());
        data.put("periods", Map.of("start_date", y.getStartDate(), "end_date", y.getEndDate(), "status",
                y.getStatus().name(), "is_current", y.isCurrent()));
        data.put("counts", counts);
        data.put("financials", Map.of("total_fees", billed, "collected_fees", paid, "pending_fees", pending,
                "fee_records", fees.size()));
        return ApiResponseDto.success(data);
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
        organizationRepository.findById(org).ifPresent(o -> {
            o.setCurrentAcademicYear(target);
            organizationRepository.save(o);
        });
    }

    private AcademicYear require(Integer org, Integer id) {
        return academicYearRepository.findByIdAndOrganization_Id(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found"));
    }

    private Map<String, Object> map(AcademicYear y) {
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

    private void fill(AcademicYear y, Map<String, Object> b) {
        y.setName(required(b, "name"));
        y.setStartDate(date(b.get("start_date")));
        y.setEndDate(date(b.get("end_date")));
        y.setCurrent(bool(b.get("is_current")));
        y.setActive(true);
        y.setStatus(y.isCurrent() ? AcademicYearStatus.Active : AcademicYearStatus.Active);
        y.setExtraData(object(b.get("extra_data")));
    }

    private void validate(String n, LocalDate s, LocalDate e) {
        if (n == null || !n.matches("\\d{4}-\\d{4}"))
            throw bad("Academic year name must be in format YYYY-YYYY");
        if (s == null || e == null)
            throw bad("Name, start date, and end date are required");
        if (!s.isBefore(e))
            throw bad("Start date must be before end date");
    }

    private AcademicYearStatus status(Object v) {
        try {
            return AcademicYearStatus.valueOf(String.valueOf(v));
        } catch (Exception e) {
            throw bad("Invalid academic year status");
        }
    }

    private String required(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (v == null || String.valueOf(v).isBlank())
            throw bad(k + " is required");
        return String.valueOf(v).trim();
    }

    private LocalDate date(Object v) {
        try {
            return v == null ? null : LocalDate.parse(String.valueOf(v).substring(0, 10));
        } catch (Exception e) {
            throw bad("Invalid date");
        }
    }

    private boolean bool(Object v) {
        return Boolean.parseBoolean(String.valueOf(v));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> object(Object v) {
        return v instanceof Map<?, ?> ? (Map<String, Object>) v : null;
    }

    private ResponseStatusException bad(String m) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
    }
}
