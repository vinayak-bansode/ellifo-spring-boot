package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherRequestDto;
import com.ellifo.backend.entity.Teacher;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.TeacherRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.TimetableRepository;
import com.ellifo.backend.repository.UserRepository;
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

  public Integer currentUserId() {
    return current.userId();
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list() {
    List<Map<String, Object>> data = teachers
        .findAllByOrganization_IdOrderByUser_FirstNameAsc(current.organizationId()).stream()
        .map(this::toTeacherResponse).toList();
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id, boolean permissionRequired) {
    if (permissionRequired)
      permissions.require(
          SecurityContextHolder.getContext().getAuthentication(), "VIEW_TEACHER", false);
    return ApiResponseDto.success(toTeacherResponse(requireTeacher(id)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, TeacherRequestDto body) {
    Teacher t = requireTeacher(id);
    if (t.getUser() == null || !"TEACHER".equals(t.getUser().getRole()))
      throw new IllegalArgumentException("Teacher not found");
    if (t.getGender() == null && t.getCreatedAt() == null) {
      t.setOrganization(t.getUser().getOrganization());
      t.setCreatedAt(Instant.now());
    }
    if (body.getGender() != null) t.setGender(java.util.Objects.toString(body.getGender(), null));
    if (body.getAddress() != null) t.setAddress(java.util.Objects.toString(body.getAddress(), null));
    if (body.getDateOfBirth() != null) t.setDateOfBirth(body.getDateOfBirth());
    if (body.getJoiningDate() != null) t.setJoiningDate(body.getJoiningDate());
    if (body.getActive() != null) t.setActive(body.getActive());
    t.setUpdatedAt(Instant.now());
    teachers.save(t);
    return ApiResponseDto.success("Teacher profile updated successfully", toTeacherResponse(t));
  }

  @Transactional
  public ApiResponseDto<?> exit(Integer id, TeacherRequestDto body) {
    Teacher t = requireTeacher(id);
    User user = t.getUser();
    if (user == null || !"TEACHER".equals(user.getRole()))
      throw new IllegalArgumentException("Teacher not found");
    LocalDate exitDate = body.getExitDate() == null ? LocalDate.now() : body.getExitDate();
    User replacement = replacementTeacher(body.getReplacementUserId());
    int movedAssignments = 0;
    TimetableTransfer timetableTransfer = new TimetableTransfer(0, List.of());
    if (replacement != null) {
      movedAssignments = transferTeacherAssignments(user, replacement);
      timetableTransfer = transferTeacherPeriods(user, replacement, exitDate);
    }
    recordTeacherExit(t, user, replacement, exitDate, body.getReason());
    return teacherExitResponse(t, movedAssignments, timetableTransfer);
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
  private int transferTeacherAssignments(User exitingTeacher, User replacement) {
    var assignmentRows = assignments.findForUser(exitingTeacher.getId(), current.organizationId());
    assignmentRows.forEach(assignment -> {
      assignment.setUser(replacement);
      assignment.setUpdatedAt(Instant.now());
    });
    if (!assignmentRows.isEmpty()) assignments.saveAll(assignmentRows);
    return assignmentRows.size();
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
  }

  private ApiResponseDto<?> teacherExitResponse(
      Teacher teacher, int movedAssignments, TimetableTransfer timetableTransfer) {
    Map<String, Object> result = new LinkedHashMap<>(toTeacherResponse(teacher));
    result.put("assignments_moved", movedAssignments);
    result.put("assignments_merged", 0);
    result.put("periods_moved", timetableTransfer.movedCount());
    result.put("clashes", timetableTransfer.clashes());
    String message =
        timetableTransfer.clashes().isEmpty()
            ? "Teacher exited"
            : "Teacher exited. Some periods clash for the replacement and need reassigning.";
    return ApiResponseDto.success(message, result);
  }

  private record TimetableTransfer(int movedCount, List<Map<String, Object>> clashes) {}

  @Transactional
  public ApiResponseDto<?> rejoin(Integer id) {
    Teacher t = requireTeacher(id);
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

  private Teacher requireTeacher(Integer id) {
    return teachers
        .findByUser_IdAndOrganization_Id(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
  }

  private Map<String, Object> toTeacherResponse(Teacher t) {
    Map<String, Object> m = new LinkedHashMap<>();
    User u = t.getUser();
    m.put("id", u.getId());
    m.put("first_name", u.getFirstName());
    m.put("last_name", u.getLastName());
    m.put("email", u.getEmail());
    m.put("phone", u.getPhone());
    m.put("avatar_url", u.getAvatarUrl());
    m.put("is_active", u.isActive());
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
