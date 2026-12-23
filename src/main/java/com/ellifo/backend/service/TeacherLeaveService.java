package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherLeaveFilterDto;
import com.ellifo.backend.dto.TeacherLeaveRequestDto;
import com.ellifo.backend.dto.TeacherLeaveStatusRequestDto;
import com.ellifo.backend.dto.TeacherLeaveResponseDto;
import com.ellifo.backend.dto.TeacherLeavePageDto;
import com.ellifo.backend.dto.TeacherLeaveSummaryDto;
import com.ellifo.backend.dto.EmptyDataResponseDto;
import com.ellifo.backend.constants.TeacherLeavePeriod;
import com.ellifo.backend.constants.TeacherLeaveStatus;
import com.ellifo.backend.constants.TeacherLeaveType;
import com.ellifo.backend.entity.TeacherLeave;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.TeacherLeaveRepository;
import jakarta.persistence.criteria.JoinType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TeacherLeaveService {
  private static final Set<TeacherLeaveStatus> ACTIVE_STATUSES = Set.of(
      TeacherLeaveStatus.PENDING, TeacherLeaveStatus.APPROVED);
  private static final Set<String> MANAGER_ROLES = Set.of("ADMIN", "CO_ORDINATOR");

  private final TeacherLeaveRepository leaveRepository;
  private final AcademicYearRepository academicYearRepository;
  private final AcademicYearService academicYearService;
  private final OrganizationService organizationService;
  private final CurrentUserService currentUserService;
  private final UserService userService;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<TeacherLeaveResponseDto>> list(TeacherLeaveFilterDto filters, Integer yearId, boolean allYears) {
    Integer organizationId = currentUserService.organizationId();
    Specification<TeacherLeave> specification = leaveListSpecification(
        filters, yearId, allYears, organizationId);
    LeaveSearchResult searchResult = findTeacherLeaves(specification, filters);
    List<TeacherLeaveResponseDto> data = searchResult.leaves().stream().map(this::toResponse).toList();
    return ApiResponseDto.success("Teacher leaves retrieved successfully", data)
        .withExtra("pagination", searchResult.pagination());
  }

  /** Combines organization, caller, year, date, status, and text filters for the list query. */
  private Specification<TeacherLeave> leaveListSpecification(
      TeacherLeaveFilterDto filters, Integer yearId, boolean allYears, Integer organizationId) {
    Integer teacherId = "TEACHER".equalsIgnoreCase(currentUserService.role())
        ? currentUserService.userId()
        : parseInteger(filters.teacherId());
    Specification<TeacherLeave> specification = organizationIs(organizationId);
    if (teacherId != null) specification = specification.and(teacherIs(teacherId));
    specification = filterByStatus(specification, filters.status());
    specification = filterByAcademicYear(specification, parseInteger(filters.academicYearId()), yearId, allYears,
        organizationId);
    specification = filterByDateRange(specification, filters.startDate(), filters.endDate());
    String search = java.util.Objects.toString(filters.search(), null);
    if (search != null) specification = specification.and(matches(search.toLowerCase(Locale.ROOT)));
    return specification;
  }

  private Specification<TeacherLeave> filterByStatus(
      Specification<TeacherLeave> specification, String statusValue) {
    String status = java.util.Objects.toString(statusValue, null);
    if (status != null && !"ALL".equalsIgnoreCase(status)) {
      specification = specification.and(statusIs(
          TeacherLeaveStatus.valueOf(status.toUpperCase(Locale.ROOT))));
    }
    return specification;
  }

  private Specification<TeacherLeave> filterByAcademicYear(
      Specification<TeacherLeave> specification,
      Integer requestedYearId,
      Integer currentYearId,
      boolean allYears,
      Integer organizationId) {
    if (allYears) return specification;
    if (requestedYearId != null
        && (currentYearId == null
            || academicYearService.findInOrganization(currentYearId, organizationId).isEmpty())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
    }
    return currentYearId == null ? specification : specification.and(yearIs(currentYearId));
  }

  private Specification<TeacherLeave> filterByDateRange(
      Specification<TeacherLeave> specification, String startValue, String endValue) {
    LocalDate start = parseDate(startValue);
    LocalDate end = parseDate(endValue);
    if ((start == null) != (end == null)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "start_date and end_date must be provided together");
    }
    if (start == null) return specification;
    if (start.isAfter(end)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "start_date cannot be after end_date");
    }
    return specification.and(overlaps(start, end));
  }

  /** Executes the filtered list query and returns its records with pagination metadata. */
  private LeaveSearchResult findTeacherLeaves(
      Specification<TeacherLeave> specification, TeacherLeaveFilterDto filters) {
    Sort sort = "start_date".equalsIgnoreCase(filters.sortBy())
        ? Sort.by("startDate")
        : Sort.by("createdAt");
    sort = "asc".equalsIgnoreCase(filters.sortOrder()) ? sort.ascending() : sort.descending();
    Integer pageNumber = parseInteger(filters.page());
    Integer limit = parseInteger(filters.limit());
    if (pageNumber != null && limit != null && pageNumber > 0 && limit > 0) {
      int pageSize = Math.min(limit, 200);
      Page<TeacherLeave> page = leaveRepository.findAll(
          specification, PageRequest.of(pageNumber - 1, pageSize, sort));
      return new LeaveSearchResult(page.getContent(), new TeacherLeavePageDto(
          page.getTotalElements(), pageNumber, pageSize, page.getTotalPages()));
    }
    List<TeacherLeave> leaves = leaveRepository.findAll(specification, sort);
    return new LeaveSearchResult(leaves, new TeacherLeavePageDto((long) leaves.size(), null, null, null));
  }

  private record LeaveSearchResult(List<TeacherLeave> leaves, TeacherLeavePageDto pagination) {}

  @Transactional(readOnly = true)
  public ApiResponseDto<TeacherLeaveSummaryDto> summary(
      String teacherIdValue, Integer yearId, boolean allYears) {
    Integer organizationId = currentUserService.organizationId();
    Integer teacherId =
        "TEACHER".equalsIgnoreCase(currentUserService.role())
            ? currentUserService.userId()
            : parseInteger(teacherIdValue);
    Specification<TeacherLeave> specification = organizationIs(organizationId);
    if (teacherId != null) specification = specification.and(teacherIs(teacherId));
    if (!allYears && yearId != null) {
      if (academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
      }
      specification = specification.and(yearIs(yearId));
    }
    List<TeacherLeave> leaves = leaveRepository.findAll(specification);
    long pending = leaves.stream().filter(l -> l.getStatus() == TeacherLeaveStatus.PENDING).count();
    long approved = leaves.stream().filter(l -> l.getStatus() == TeacherLeaveStatus.APPROVED).count();
    long rejected = leaves.stream().filter(l -> l.getStatus() == TeacherLeaveStatus.REJECTED).count();
    long cancelled = leaves.stream().filter(l -> l.getStatus() == TeacherLeaveStatus.CANCELLED).count();
    double approvedDays =
        leaves.stream()
            .filter(l -> l.getStatus() == TeacherLeaveStatus.APPROVED)
            .mapToDouble(
                l ->
                    l.isHalfDay()
                        ? 0.5
                        : ChronoUnit.DAYS.between(l.getStartDate(), l.getEndDate()) + 1)
            .sum();
    return ApiResponseDto.success(
        "Leave summary retrieved successfully",
        new TeacherLeaveSummaryDto(
            leaves.size(), pending, approved, rejected, cancelled, approvedDays));
  }

  @Transactional
  public ApiResponseDto<TeacherLeaveResponseDto> submitLeaveApplication(TeacherLeaveRequestDto input) {
    Integer organizationId = currentUserService.organizationId();
    Integer currentUserId = currentUserService.userId();
    var teacher = applicantTeacher(input.getTeacherId(), currentUserId, organizationId);
    LocalDate start = input.getStartDate();
    LocalDate end = input.getEndDate();
    boolean halfDay = Boolean.TRUE.equals(input.getHalfDay());
    TeacherLeavePeriod period = input.getHalfDayPeriod();
    period = normalizeHalfDayPeriod(halfDay, period);
    if (hasOverlappingLeave(organizationId, teacher.getId(), start, end)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "You already have a pending or approved leave request for the selected date range");
    }
    Integer yearId = resolveLeaveAcademicYear(input.getAcademicYearId(), start, organizationId);
    return ApiResponseDto.success(
        "Leave application submitted successfully",
        toResponse(saveLeaveApplication(input, organizationId, teacher, yearId, start, end, halfDay, period)));
  }

  /** Applies a leave for the caller or verifies that a manager may apply for another teacher. */
  private com.ellifo.backend.entity.User applicantTeacher(
      Integer requestedTeacherId, Integer currentUserId, Integer organizationId) {
    Integer teacherId = requestedTeacherId == null ? currentUserId : requestedTeacherId;
    if (!teacherId.equals(currentUserId)
        && !MANAGER_ROLES.contains(currentUserService.role().toUpperCase(Locale.ROOT))) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You can only apply for your own leave");
    }
    var teacher = userService.requireInOrganization(teacherId, organizationId);
    if (!"TEACHER".equalsIgnoreCase(teacher.getRole())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Leave can only be applied for a teacher");
    }
    return teacher;
  }

  private TeacherLeavePeriod normalizeHalfDayPeriod(
      boolean halfDay, TeacherLeavePeriod requestedPeriod) {
    return halfDay
        ? (requestedPeriod == null ? TeacherLeavePeriod.FIRST_HALF : requestedPeriod)
        : null;
  }

  /** Checks the requested date range against pending and approved applications. */
  private boolean hasOverlappingLeave(
      Integer organizationId, Integer teacherId, LocalDate start, LocalDate end) {
    return !leaveRepository
        .findAllByOrganization_IdAndTeacher_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            organizationId, teacherId, ACTIVE_STATUSES, end, start)
        .isEmpty();
  }

  /** Uses the supplied year or finds the school year containing the leave start date. */
  private Integer resolveLeaveAcademicYear(
      Integer requestedYearId, LocalDate startDate, Integer organizationId) {
    if (requestedYearId != null) {
      if (academicYearService.findInOrganization(requestedYearId, organizationId).isEmpty()) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
      }
      return requestedYearId;
    }
    return academicYearRepository.findAllByOrganization_Id(organizationId).stream()
        .filter(year -> !startDate.isBefore(year.getStartDate()) && !startDate.isAfter(year.getEndDate()))
        .sorted(java.util.Comparator.comparing(com.ellifo.backend.entity.AcademicYear::isCurrent)
            .reversed()
            .thenComparing(com.ellifo.backend.entity.AcademicYear::getId,
                java.util.Comparator.reverseOrder()))
        .map(com.ellifo.backend.entity.AcademicYear::getId)
        .findFirst()
        .orElse(currentUserService.academicYearId());
  }

  /** Creates and persists the leave record with its school and academic-year references. */
  private TeacherLeave saveLeaveApplication(
      TeacherLeaveRequestDto input,
      Integer organizationId,
      com.ellifo.backend.entity.User teacher,
      Integer yearId,
      LocalDate start,
      LocalDate end,
      boolean halfDay,
      TeacherLeavePeriod period) {
    TeacherLeave leave = new TeacherLeave();
    leave.setOrganization(
        organizationService
            .findActive(organizationId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
    leave.setTeacher(teacher);
    leave.setAcademicYear(
        yearId == null
            ? null
            : academicYearService
                .findInOrganization(yearId, organizationId)
                .orElseThrow(
                    () ->
                        new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Academic year not found")));
    leave.setLeaveType(input.getLeaveType());
    leave.setStartDate(start);
    leave.setEndDate(end);
    leave.setHalfDay(halfDay);
    leave.setHalfDayPeriod(period);
    leave.setReason(java.util.Objects.toString(input.getReason(), null));
    leave.setStatus(TeacherLeaveStatus.PENDING);
    return leaveRepository.save(leave);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<TeacherLeaveResponseDto> get(Integer leaveId) {
    TeacherLeave leave = requireLeave(leaveId);
    ensureOwnerOrManager(leave);
    return ApiResponseDto.success(toResponse(leave));
  }

  @Transactional
  public ApiResponseDto<TeacherLeaveResponseDto> updateStatus(
      Integer leaveId, TeacherLeaveStatusRequestDto input) {
    TeacherLeaveStatus status = input.getStatus();
    TeacherLeave leave = requireLeave(leaveId);
    leave.setStatus(status);
    leave.setRejectionReason(
        status == TeacherLeaveStatus.REJECTED ? java.util.Objects.toString(input.getRejectionReason(), null) : null);
    leave.setActionBy(
        userService.requireInOrganization(
            currentUserService.userId(), currentUserService.organizationId()));
    leave.setActionAt(Instant.now());
    return ApiResponseDto.success(
        "Leave request " + status.name().toLowerCase(Locale.ROOT) + " successfully", toResponse(leave));
  }

  @Transactional
  public ApiResponseDto<TeacherLeaveResponseDto> cancel(Integer leaveId) {
    TeacherLeave leave = requireLeave(leaveId);
    if (!leave.getTeacher().getId().equals(currentUserService.userId())) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Leave request not found or unauthorized");
    }
    if (leave.getStatus() != TeacherLeaveStatus.PENDING) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only pending leave requests can be cancelled");
    }
    leave.setStatus(TeacherLeaveStatus.CANCELLED);
    return ApiResponseDto.success("Leave request cancelled successfully", toResponse(leave));
  }

  @Transactional
  public ApiResponseDto<EmptyDataResponseDto> delete(Integer leaveId) {
    TeacherLeave leave = requireLeave(leaveId);
    ensureOwnerOrManager(leave);
    leaveRepository.delete(leave);
    return ApiResponseDto.success("Leave request deleted successfully", new EmptyDataResponseDto());
  }

  private TeacherLeave requireLeave(Integer leaveId) {
    return leaveRepository
        .findByIdAndOrganization_Id(leaveId, currentUserService.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found"));
  }

  private void ensureOwnerOrManager(TeacherLeave leave) {
    if (!MANAGER_ROLES.contains(currentUserService.role().toUpperCase(Locale.ROOT))
        && !leave.getTeacher().getId().equals(currentUserService.userId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found");
    }
  }

  private TeacherLeaveResponseDto toResponse(TeacherLeave leave) {
    TeacherLeaveResponseDto.UserSummary teacher = new TeacherLeaveResponseDto.UserSummary(
        leave.getTeacher().getId(), leave.getTeacher().getFirstName(),
        leave.getTeacher().getLastName(), leave.getTeacher().getEmail(), leave.getTeacher().getPhone());
    TeacherLeaveResponseDto.UserSummary actionBy = leave.getActionBy() == null ? null
        : new TeacherLeaveResponseDto.UserSummary(
            leave.getActionBy().getId(), leave.getActionBy().getFirstName(),
            leave.getActionBy().getLastName(), leave.getActionBy().getEmail(), null);
    return new TeacherLeaveResponseDto(
        leave.getId(), leave.getOrganization().getId(), leave.getTeacher().getId(),
        leave.getAcademicYear() == null ? null : leave.getAcademicYear().getId(),
        leave.getLeaveType(), leave.getStartDate(), leave.getEndDate(), leave.isHalfDay(),
        leave.getHalfDayPeriod(), leave.getReason(), leave.getStatus(), leave.getRejectionReason(),
        leave.getActionBy() == null ? null : leave.getActionBy().getId(), leave.getActionAt(),
        leave.getCreatedAt(), teacher, actionBy);
  }

  private Specification<TeacherLeave> organizationIs(Integer organizationId) {
    return (root, query, cb) -> cb.equal(root.get("organization").get("id"), organizationId);
  }

  private Specification<TeacherLeave> teacherIs(Integer teacherId) {
    return (root, query, cb) -> cb.equal(root.get("teacher").get("id"), teacherId);
  }

  private Specification<TeacherLeave> yearIs(Integer yearId) {
    return (root, query, cb) -> cb.equal(root.get("academicYear").get("id"), yearId);
  }

  private Specification<TeacherLeave> statusIs(TeacherLeaveStatus status) {
    return (root, query, cb) -> cb.equal(root.get("status"), status);
  }

  private Specification<TeacherLeave> overlaps(LocalDate start, LocalDate end) {
    return (root, query, cb) ->
        cb.and(
            cb.lessThanOrEqualTo(root.get("startDate"), end),
            cb.greaterThanOrEqualTo(root.get("endDate"), start));
  }

  private Specification<TeacherLeave> matches(String search) {
    return (root, query, cb) -> {
      var teacher = root.join("teacher", JoinType.LEFT);
      String pattern = "%" + search + "%";
      return cb.or(
          cb.like(cb.lower(root.get("reason")), pattern),
          cb.like(cb.lower(root.get("leaveType")), pattern),
          cb.like(cb.lower(teacher.get("firstName")), pattern),
          cb.like(cb.lower(teacher.get("lastName")), pattern),
          cb.like(cb.lower(teacher.get("email")), pattern));
    };
  }

  private LocalDate requiredDate(Object value, String field) {
    LocalDate parsed = parseDate(value == null ? null : value.toString());
    if (parsed == null)
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, field + " is required and must be YYYY-MM-DD");
    return parsed;
  }

  private LocalDate parseDate(String value) {
    if (java.util.Objects.toString(value, null) == null) return null;
    try {
      return LocalDate.parse(value.trim());
    } catch (Exception exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date: " + value);
    }
  }

  private Integer parseInteger(Object value) {
    if (value instanceof Number n) return n.intValue();
    try {
      return java.util.Objects.toString(value == null ? null : value.toString(), null) == null
          ? null
          : Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid numeric filter");
    }
  }

}
