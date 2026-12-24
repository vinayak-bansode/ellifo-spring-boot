package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherRequestDto;
import com.ellifo.backend.entity.Teacher;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.TeacherRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.TimetableRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.repository.RefreshTokenRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TeacherManagementService {
  private final TeacherRepository teachers;
  private final UserRepository users;
  private final CurrentUserService current;
  private final TeacherStandardSubjectRepository assignments;
  private final TimetableRepository timetables;
  private final PermissionEvaluator permissions;
  private final RefreshTokenRepository refreshTokens;

  public Integer currentUserId() {
    return current.userId();
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list() {
    Map<Integer, Teacher> profiles = new HashMap<>();
    teachers.findAllByOrganization_Id(current.organizationId())
        .forEach(profile -> profiles.put(profile.getUser().getId(), profile));
    List<Map<String, Object>> data = users
        .findAllByOrganization_IdAndRoleIgnoreCase(current.organizationId(), "TEACHER").stream()
        .sorted(Comparator.comparing(User::getFirstName, Comparator.nullsFirst(String::compareToIgnoreCase)))
        .map(user -> toTeacherResponse(user, profiles.get(user.getId()))).toList();
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id, boolean permissionRequired) {
    if (permissionRequired)
      permissions.require(
          SecurityContextHolder.getContext().getAuthentication(), "VIEW_TEACHER", false);
    User user = requireTeacherUser(id);
    return ApiResponseDto.success(toTeacherResponse(
        user, teachers.findByUser_IdAndOrganization_Id(id, current.organizationId()).orElse(null)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, TeacherRequestDto body) {
    User user = requireTeacherUser(id);
    Teacher t = findOrCreateTeacher(user);
    if (body.getGender() != null) t.setGender(java.util.Objects.toString(body.getGender(), null));
    if (body.getAddress() != null) t.setAddress(java.util.Objects.toString(body.getAddress(), null));
    if (body.getDateOfBirth() != null) t.setDateOfBirth(body.getDateOfBirth());
    if (body.getJoiningDate() != null) t.setJoiningDate(body.getJoiningDate());
    if (body.getActive() != null) t.setActive(body.getActive());
    t.setUpdatedAt(Instant.now());
    teachers.save(t);
    return ApiResponseDto.success("Teacher profile updated successfully", toTeacherResponse(user, t));
  }

  @Transactional
  public ApiResponseDto<?> exit(Integer id, TeacherRequestDto body) {
    User user = users.findByIdAndOrganization_Id(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
    if ("ADMIN".equalsIgnoreCase(user.getRole()))
      throw new IllegalArgumentException("An admin cannot be exited");
    if (current.userId().equals(id))
      throw new IllegalArgumentException("You cannot exit yourself");
    if (!"TEACHER".equalsIgnoreCase(user.getRole()))
      throw new IllegalArgumentException("Teacher not found");
    Teacher t = findOrCreateTeacher(user);
    LocalDate exitDate = body.getExitDate() == null ? LocalDate.now() : body.getExitDate();
    User replacement = replacementTeacher(body.getReplacementUserId());
    AssignmentTransfer assignmentTransfer = new AssignmentTransfer(0, 0);
    TimetableTransfer timetableTransfer = new TimetableTransfer(0, List.of());
    if (replacement != null) {
      assignmentTransfer = transferTeacherAssignments(user, replacement);
      timetableTransfer = transferTeacherPeriods(user, replacement, exitDate);
    }
    recordTeacherExit(t, user, replacement, exitDate, body.getReason());
    Map<String, Integer> pending = replacement == null ? pendingTeacherWork(user, exitDate) : Map.of();
    return teacherExitResponse(user, t, assignmentTransfer, timetableTransfer, pending);
  }

  private Map<String, Integer> pendingTeacherWork(User user, LocalDate exitDate) {
    Integer yearId = current.academicYearId();
    if (yearId == null) return Map.of();
    int pendingAssignments = (int) assignments.findForUser(user.getId(), current.organizationId()).stream()
        .filter(row -> row.getAcademicYear() != null && yearId.equals(row.getAcademicYear().getId()))
        .count();
    int pendingPeriods = (int) timetables
        .findAllByOrganization_IdAndAcademicYear_Id(current.organizationId(), yearId).stream()
        .filter(row -> row.getUser() != null && user.getId().equals(row.getUser().getId()))
        .filter(row -> row.isActive())
        .filter(row -> row.getSpecificDate() == null || !row.getSpecificDate().isBefore(exitDate))
        .count();
    return Map.of("assignments", pendingAssignments, "periods", pendingPeriods);
  }

  /** Finds the requested replacement and enforces that it is an active teacher in this school. */
  private User replacementTeacher(Integer replacementUserId) {
    if (replacementUserId == null) return null;
    User replacement = users.findByIdAndOrganization_Id(replacementUserId, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Replacement teacher not found"));
    if (!"TEACHER".equals(replacement.getRole()) || !replacement.isActive()) {
      throw new IllegalArgumentException("Replacement must be an active teacher");
    }
    return replacement;
  }

  /** Reassigns all teacher-subject rows in one save operation. */
  private AssignmentTransfer transferTeacherAssignments(User exitingTeacher, User replacement) {
    var assignmentRows = assignments.findForUser(exitingTeacher.getId(), current.organizationId());
    int moved = 0;
    int merged = 0;
    for (var assignment : assignmentRows) {
      var existing = assignments.findMatchingAssignment(
          current.organizationId(), replacement.getId(), assignment.getType(),
          assignment.getStandard() == null ? null : assignment.getStandard().getId(),
          assignment.getSubject() == null ? null : assignment.getSubject().getId(),
          assignment.getAcademicYear() == null ? null : assignment.getAcademicYear().getId());
      if (existing.isPresent()) {
        assignments.delete(assignment);
        merged++;
      } else {
        assignment.setUser(replacement);
        assignment.setUpdatedAt(Instant.now());
        assignments.save(assignment);
        moved++;
      }
    }
    return new AssignmentTransfer(moved, merged);
  }

  /** Moves future timetable periods and reports any replacement schedule conflicts. */
  private TimetableTransfer transferTeacherPeriods(
      User exitingTeacher, User replacement, LocalDate exitDate) {
    Integer year = current.academicYearId();
    if (year == null) return new TimetableTransfer(0, List.of());
    var allPeriods = timetables.findAllByOrganization_IdAndAcademicYear_Id(
        current.organizationId(), year);
    var exitingPeriods = allPeriods.stream()
        .filter(period -> period.getUser() != null
            && period.getUser().getId().equals(exitingTeacher.getId()))
        .toList();
    List<com.ellifo.backend.entity.Timetable> moved = new ArrayList<>();
    List<Map<String, Object>> clashes = new ArrayList<>();
    for (var period : exitingPeriods) {
      if (period.getSpecificDate() != null && period.getSpecificDate().isBefore(exitDate)) continue;
      if (hasReplacementTimetableConflict(allPeriods, period, replacement)) {
        clashes.add(Map.of(
            "period_id", period.getId(),
            "standard_id", period.getStandard().getId(),
            "day_of_week", period.getDayOfWeek()));
        continue;
      }
      period.setUser(replacement);
      period.setUpdatedAt(Instant.now());
      moved.add(period);
    }
    if (!moved.isEmpty()) timetables.saveAll(moved);
    return new TimetableTransfer(moved.size(), clashes);
  }

  private boolean hasReplacementTimetableConflict(
      List<com.ellifo.backend.entity.Timetable> allPeriods,
      com.ellifo.backend.entity.Timetable candidate,
      User replacement) {
    return allPeriods.stream()
        .filter(other -> other.getUser() != null
            && other.getUser().getId().equals(replacement.getId()))
        .filter(other -> !other.getId().equals(candidate.getId()))
        .filter(other -> Objects.equals(other.getSpecificDate(), candidate.getSpecificDate())
            && Objects.equals(other.getDayOfWeek(), candidate.getDayOfWeek()))
        .anyMatch(other -> other.getStartTime().isBefore(candidate.getEndTime())
            && other.getEndTime().isAfter(candidate.getStartTime()));
  }

  /** Marks both teacher and account inactive and records the reason and replacement. */
  private void recordTeacherExit(
      Teacher teacher, User user, User replacement, LocalDate exitDate, String reason) {
    teacher.setActive(false);
    teacher.setExitDate(exitDate);
    teacher.setExitReason(java.util.Objects.toString(reason, null));
    teacher.setExitedBy(current.requireUser(current.userId()));
    teacher.setReplacementUser(replacement);
    user.setActive(false);
    teacher.setUpdatedAt(Instant.now());
    teachers.save(teacher);
    users.save(user);
    refreshTokens.deleteAllByUser_Id(user.getId());
  }

  private ApiResponseDto<?> teacherExitResponse(
      User user, Teacher teacher, AssignmentTransfer assignmentTransfer,
      TimetableTransfer timetableTransfer, Map<String, Integer> pending) {
    Map<String, Object> result = new LinkedHashMap<>(toTeacherResponse(user, teacher));
    result.put("assignments_moved", assignmentTransfer.moved());
    result.put("assignments_merged", assignmentTransfer.merged());
    result.put("periods_moved", timetableTransfer.movedCount());
    result.put("clashes", timetableTransfer.clashes());
    result.put("pending", pending);
    String message =
        timetableTransfer.clashes().isEmpty()
            ? assignmentTransfer.moved() + assignmentTransfer.merged() + timetableTransfer.movedCount() > 0
                ? "Teacher exited. " + (assignmentTransfer.moved() + assignmentTransfer.merged())
                    + " assignment(s) and " + timetableTransfer.movedCount() + " period(s) handed over."
                : "Teacher exited"
            : "Teacher exited. Some periods clash for the replacement and need reassigning.";
    return ApiResponseDto.success(message, result);
  }

  private record TimetableTransfer(int movedCount, List<Map<String, Object>> clashes) {}
  private record AssignmentTransfer(int moved, int merged) {}

  @Transactional
  public ApiResponseDto<?> rejoin(Integer id) {
    User user = requireTeacherUser(id);
    Teacher t = findOrCreateTeacher(user);
    t.setActive(true);
    t.setExitDate(null);
    t.setExitReason(null);
    t.setReplacementUser(null);
    t.setUpdatedAt(Instant.now());
    t.getUser().setActive(true);
    teachers.save(t);
    users.save(t.getUser());
    return ApiResponseDto.success("Teacher rejoined", null);
  }

  private User requireTeacherUser(Integer id) {
    return users.findByIdAndOrganization_Id(id, current.organizationId())
        .filter(user -> "TEACHER".equalsIgnoreCase(user.getRole()))
        .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
  }

  private Teacher findOrCreateTeacher(User user) {
    return teachers.findByUser_IdAndOrganization_Id(user.getId(), current.organizationId())
        .orElseGet(() -> {
          Teacher created = new Teacher();
          created.setUser(user);
          created.setOrganization(user.getOrganization());
          created.setActive(true);
          Instant now = Instant.now();
          created.setCreatedAt(now);
          created.setUpdatedAt(now);
          return teachers.save(created);
        });
  }

  private Map<String, Object> toTeacherResponse(User u, Teacher t) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", u.getId());
    m.put("first_name", u.getFirstName());
    m.put("last_name", u.getLastName());
    m.put("email", u.getEmail());
    m.put("phone", u.getPhone());
    m.put("avatar_url", u.getAvatarUrl());
    m.put("is_active", u.isActive());
    if (t == null) {
      m.put("teacher_profile", null);
      return m;
    }
    Map<String, Object> p = new LinkedHashMap<>();
    p.put("id", t.getId());
    p.put("user_id", u.getId());
    p.put("organization_id", t.getOrganization() == null ? null : t.getOrganization().getId());
    p.put("gender", t.getGender());
    p.put("date_of_birth", t.getDateOfBirth());
    p.put("address", t.getAddress());
    p.put("joining_date", t.getJoiningDate());
    p.put("is_active", t.isActive());
    p.put("exit_date", t.getExitDate());
    p.put("exit_reason", t.getExitReason());
    p.put(
        "replacement_user_id",
        t.getReplacementUser() == null ? null : t.getReplacementUser().getId());
    m.put("teacher_profile", p);
    return m;
  }


  private LocalDate parseDate(Object o) {
    if (o == null || String.valueOf(o).isBlank()) return null;
    return LocalDate.parse(String.valueOf(o).substring(0, 10));
  }
}
