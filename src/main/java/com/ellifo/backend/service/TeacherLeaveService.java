package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherLeaveFilterDto;
import com.ellifo.backend.entity.TeacherLeave;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.TeacherLeaveRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.criteria.JoinType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TeacherLeaveService {
    private static final Set<String> LEAVE_TYPES = Set.of(
            "CASUAL", "SICK", "MATERNITY", "PATERNITY", "UNPAID", "OTHER");
    private static final Set<String> ACTIVE_STATUSES = Set.of("PENDING", "APPROVED");
    private static final Set<String> MANAGER_ROLES = Set.of("ADMIN", "CO_ORDINATOR");

    private final TeacherLeaveRepository leaveRepository;
    private final AcademicYearRepository academicYearRepository;
    private final AcademicYearService academicYearService;
    private final OrganizationService organizationService;
    private final CurrentUserService currentUserService;
    private final UserService userService;

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> list(TeacherLeaveFilterDto filters) {
        Integer organizationId = currentUserService.organizationId();
        Integer teacherFilter = "TEACHER".equalsIgnoreCase(currentUserService.role())
                ? currentUserService.userId()
                : integer(filters.teacherId());
        Specification<TeacherLeave> specification = organizationIs(organizationId);
        if (teacherFilter != null)
            specification = specification.and(teacherIs(teacherFilter));

        String status = text(filters.status());
        if (status != null && !"ALL".equalsIgnoreCase(status)) {
            specification = specification.and(statusIs(status.toUpperCase(Locale.ROOT)));
        }

        String yearValue = text(filters.academicYearId());
        if (!"all".equalsIgnoreCase(yearValue)) {
            Integer academicYearId = yearValue == null
                    ? organizationService.currentAcademicYearId(organizationId)
                    : integer(yearValue);
            if (yearValue != null && (academicYearId == null
                    || academicYearService.findInOrganization(academicYearId, organizationId).isEmpty())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
            }
            if (academicYearId != null)
                specification = specification.and(yearIs(academicYearId));
        }

        LocalDate rangeStart = date(filters.startDate());
        LocalDate rangeEnd = date(filters.endDate());
        if ((rangeStart == null) != (rangeEnd == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "start_date and end_date must be provided together");
        }
        if (rangeStart != null) {
            if (rangeStart.isAfter(rangeEnd))
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "start_date cannot be after end_date");
            specification = specification.and(overlaps(rangeStart, rangeEnd));
        }

        String search = text(filters.search());
        if (search != null)
            specification = specification.and(matches(search.toLowerCase(Locale.ROOT)));
        Sort sort = "start_date".equalsIgnoreCase(filters.sortBy())
                ? Sort.by("startDate")
                : Sort.by("createdAt");
        sort = "asc".equalsIgnoreCase(filters.sortOrder()) ? sort.ascending() : sort.descending();

        Integer pageNumber = integer(filters.page());
        Integer limit = integer(filters.limit());
        List<TeacherLeave> leaves;
        Map<String, Object> pagination = null;
        if (pageNumber != null && limit != null && pageNumber > 0 && limit > 0) {
            Page<TeacherLeave> page = leaveRepository.findAll(
                    specification, PageRequest.of(pageNumber - 1, Math.min(limit, 200), sort));
            leaves = page.getContent();
            pagination = Map.of("total", page.getTotalElements(), "page", pageNumber,
                    "limit", Math.min(limit, 200), "totalPages", page.getTotalPages());
        } else {
            leaves = leaveRepository.findAll(specification, sort);
            pagination = Map.of("total", leaves.size());
        }
        List<Map<String, Object>> data = leaves.stream().map(this::toMap).toList();
        return ApiResponseDto.success("Teacher leaves retrieved successfully", data)
                .withExtra("pagination", pagination);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> summary(String teacherIdValue, String academicYearValue) {
        Integer organizationId = currentUserService.organizationId();
        Integer teacherId = "TEACHER".equalsIgnoreCase(currentUserService.role())
                ? currentUserService.userId()
                : integer(teacherIdValue);
        Specification<TeacherLeave> specification = organizationIs(organizationId);
        if (teacherId != null)
            specification = specification.and(teacherIs(teacherId));
        Integer yearId = text(academicYearValue) == null
                ? organizationService.currentAcademicYearId(organizationId)
                : integer(academicYearValue);
        if (yearId != null) {
            if (academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
            }
            specification = specification.and(yearIs(yearId));
        }
        List<TeacherLeave> leaves = leaveRepository.findAll(specification);
        long pending = leaves.stream().filter(l -> "PENDING".equals(l.getStatus())).count();
        long approved = leaves.stream().filter(l -> "APPROVED".equals(l.getStatus())).count();
        long rejected = leaves.stream().filter(l -> "REJECTED".equals(l.getStatus())).count();
        long cancelled = leaves.stream().filter(l -> "CANCELLED".equals(l.getStatus())).count();
        double approvedDays = leaves.stream().filter(l -> "APPROVED".equals(l.getStatus()))
                .mapToDouble(l -> l.isHalfDay() ? 0.5 : ChronoUnit.DAYS.between(l.getStartDate(), l.getEndDate()) + 1)
                .sum();
        return ApiResponseDto.success("Leave summary retrieved successfully", Map.of("total", leaves.size(),
                "pending", pending, "approved", approved, "rejected", rejected,
                "cancelled", cancelled, "totalApprovedDays", approvedDays));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> apply(Map<String, Object> input) {
        Integer organizationId = currentUserService.organizationId();
        Integer currentUserId = currentUserService.userId();
        Integer teacherId = integer(input.get("teacher_id"));
        if (teacherId == null)
            teacherId = currentUserId;
        if (!teacherId.equals(currentUserId)
                && !MANAGER_ROLES.contains(currentUserService.role().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only apply for your own leave");
        }
        var teacher = userService.requireInOrganization(teacherId, organizationId);
        if (!"TEACHER".equalsIgnoreCase(teacher.getRole())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Leave can only be applied for a teacher");
        }
        LocalDate start = requiredDate(input.get("start_date"), "start_date");
        LocalDate end = requiredDate(input.get("end_date"), "end_date");
        if (start.isAfter(end))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Start date cannot be after end date");
        String type = text(input.get("leave_type"));
        type = type == null ? "CASUAL" : type.toUpperCase(Locale.ROOT);
        if (!LEAVE_TYPES.contains(type))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid leave_type");
        boolean halfDay = Boolean.parseBoolean(String.valueOf(input.getOrDefault("half_day", false)));
        String period = text(input.get("half_day_period"));
        if (halfDay) {
            period = period == null ? "FIRST_HALF" : period.toUpperCase(Locale.ROOT);
            if (!Set.of("FIRST_HALF", "SECOND_HALF").contains(period)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid half_day_period");
            }
        } else
            period = null;
        if (!leaveRepository
                .findAllByOrganization_IdAndTeacher_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        organizationId, teacherId, ACTIVE_STATUSES, end, start)
                .isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You already have a pending or approved leave request for the selected date range");
        }

        Integer yearId = integer(input.get("academic_year_id"));
        if (yearId == null) {
            yearId = academicYearRepository.findAllByOrganization_Id(organizationId).stream()
                    .filter(year -> !start.isBefore(year.getStartDate()) && !start.isAfter(year.getEndDate()))
                    .sorted(java.util.Comparator.comparing(com.ellifo.backend.entity.AcademicYear::isCurrent)
                            .reversed().thenComparing(com.ellifo.backend.entity.AcademicYear::getId,
                                    java.util.Comparator.reverseOrder()))
                    .map(com.ellifo.backend.entity.AcademicYear::getId).findFirst()
                    .orElse(organizationService.currentAcademicYearId(organizationId));
        } else if (academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
        }

        TeacherLeave leave = new TeacherLeave();
        leave.setOrganization(organizationService.findActive(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
        leave.setTeacher(teacher);
        leave.setAcademicYear(yearId == null ? null
                : academicYearService.findInOrganization(yearId, organizationId)
                        .orElseThrow(
                                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found")));
        leave.setLeaveType(type);
        leave.setStartDate(start);
        leave.setEndDate(end);
        leave.setHalfDay(halfDay);
        leave.setHalfDayPeriod(period);
        leave.setReason(text(input.get("reason")));
        leave.setStatus("PENDING");
        return ApiResponseDto.success("Leave application submitted successfully", toMap(leaveRepository.save(leave)));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> get(Integer leaveId) {
        TeacherLeave leave = requireLeave(leaveId);
        ensureOwnerOrManager(leave);
        return ApiResponseDto.success(toMap(leave));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> updateStatus(Integer leaveId, Map<String, Object> input) {
        String status = text(input.get("status"));
        if (status == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status is required");
        status = status.toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be APPROVED or REJECTED");
        }
        TeacherLeave leave = requireLeave(leaveId);
        leave.setStatus(status);
        leave.setRejectionReason("REJECTED".equals(status) ? text(input.get("rejection_reason")) : null);
        leave.setActionBy(
                userService.requireInOrganization(currentUserService.userId(), currentUserService.organizationId()));
        leave.setActionAt(Instant.now());
        return ApiResponseDto.success("Leave request " + status.toLowerCase(Locale.ROOT) + " successfully",
                toMap(leave));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> cancel(Integer leaveId) {
        TeacherLeave leave = requireLeave(leaveId);
        if (!leave.getTeacher().getId().equals(currentUserService.userId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found or unauthorized");
        }
        if (!"PENDING".equals(leave.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending leave requests can be cancelled");
        }
        leave.setStatus("CANCELLED");
        return ApiResponseDto.success("Leave request cancelled successfully", toMap(leave));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> delete(Integer leaveId) {
        TeacherLeave leave = requireLeave(leaveId);
        ensureOwnerOrManager(leave);
        leaveRepository.delete(leave);
        return ApiResponseDto.success("Leave request deleted successfully", Map.of());
    }

    private TeacherLeave requireLeave(Integer leaveId) {
        return leaveRepository.findByIdAndOrganization_Id(leaveId, currentUserService.organizationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found"));
    }

    private void ensureOwnerOrManager(TeacherLeave leave) {
        if (!MANAGER_ROLES.contains(currentUserService.role().toUpperCase(Locale.ROOT))
                && !leave.getTeacher().getId().equals(currentUserService.userId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found");
        }
    }

    private Map<String, Object> toMap(TeacherLeave leave) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", leave.getId());
        item.put("organization_id", leave.getOrganization().getId());
        item.put("teacher_id", leave.getTeacher().getId());
        item.put("academic_year_id", leave.getAcademicYear() == null ? null : leave.getAcademicYear().getId());
        item.put("leave_type", leave.getLeaveType());
        item.put("start_date", leave.getStartDate());
        item.put("end_date", leave.getEndDate());
        item.put("half_day", leave.isHalfDay());
        item.put("half_day_period", leave.getHalfDayPeriod());
        item.put("reason", leave.getReason());
        item.put("status", leave.getStatus());
        item.put("rejection_reason", leave.getRejectionReason());
        item.put("action_by", leave.getActionBy() == null ? null : leave.getActionBy().getId());
        item.put("action_at", leave.getActionAt());
        item.put("created_at", leave.getCreatedAt());
        Map<String, Object> teacher = new LinkedHashMap<>();
        teacher.put("id", leave.getTeacher().getId());
        teacher.put("first_name", leave.getTeacher().getFirstName());
        teacher.put("last_name", leave.getTeacher().getLastName());
        teacher.put("email", leave.getTeacher().getEmail());
        teacher.put("phone", leave.getTeacher().getPhone());
        item.put("Teacher", teacher);
        if (leave.getActionBy() != null) {
            Map<String, Object> actionBy = new LinkedHashMap<>();
            actionBy.put("id", leave.getActionBy().getId());
            actionBy.put("first_name", leave.getActionBy().getFirstName());
            actionBy.put("last_name", leave.getActionBy().getLastName());
            actionBy.put("email", leave.getActionBy().getEmail());
            item.put("ActionBy", actionBy);
        }
        return item;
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

    private Specification<TeacherLeave> statusIs(String status) {
        return (root, query, cb) -> cb.equal(cb.upper(root.get("status")), status);
    }

    private Specification<TeacherLeave> overlaps(LocalDate start, LocalDate end) {
        return (root, query, cb) -> cb.and(cb.lessThanOrEqualTo(root.get("startDate"), end),
                cb.greaterThanOrEqualTo(root.get("endDate"), start));
    }

    private Specification<TeacherLeave> matches(String search) {
        return (root, query, cb) -> {
            var teacher = root.join("teacher", JoinType.LEFT);
            String pattern = "%" + search + "%";
            return cb.or(cb.like(cb.lower(root.get("reason")), pattern),
                    cb.like(cb.lower(root.get("leaveType")), pattern),
                    cb.like(cb.lower(teacher.get("firstName")), pattern),
                    cb.like(cb.lower(teacher.get("lastName")), pattern),
                    cb.like(cb.lower(teacher.get("email")), pattern));
        };
    }

    private LocalDate requiredDate(Object value, String field) {
        LocalDate parsed = date(value == null ? null : value.toString());
        if (parsed == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required and must be YYYY-MM-DD");
        return parsed;
    }

    private LocalDate date(String value) {
        if (text(value) == null)
            return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date: " + value);
        }
    }

    private Integer integer(Object value) {
        if (value instanceof Number n)
            return n.intValue();
        try {
            return text(value == null ? null : value.toString()) == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid numeric filter");
        }
    }

    private String text(Object value) {
        return value == null || value.toString().isBlank() ? null : value.toString().trim();
    }
}
