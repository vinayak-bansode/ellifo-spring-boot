package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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
    List<Map<String, Object>> data =
        teachers.findAllByOrganization_Id(current.organizationId()).stream()
            .map(this::view)
            .sorted(
                Comparator.comparing(
                    x -> String.valueOf(x.get("first_name")), String.CASE_INSENSITIVE_ORDER))
            .toList();
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id, boolean permissionRequired) {
    if (permissionRequired)
      permissions.require(
          SecurityContextHolder.getContext().getAuthentication(), "VIEW_TEACHER", false);
    return ApiResponseDto.success(view(find(id)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> body) {
    Teacher t = find(id);
    if (t.getUser() == null || !"TEACHER".equals(t.getUser().getRole()))
      throw new IllegalArgumentException("Teacher not found");
    if (t.getGender() == null && t.getCreatedAt() == null) {
      t.setOrganization(t.getUser().getOrganization());
      t.setCreatedAt(Instant.now());
    }
    if (body.containsKey("gender")) t.setGender(text(body.get("gender")));
    if (body.containsKey("address")) t.setAddress(text(body.get("address")));
    if (body.containsKey("date_of_birth")) t.setDateOfBirth(date(body.get("date_of_birth")));
    if (body.containsKey("joining_date")) t.setJoiningDate(date(body.get("joining_date")));
    if (body.get("is_active") instanceof Boolean active) t.setActive(active);
    t.setUpdatedAt(Instant.now());
    teachers.save(t);
    return ApiResponseDto.success("Teacher profile updated successfully", view(t));
  }

  @Transactional
  public ApiResponseDto<?> exit(Integer id, Map<String, Object> body) {
    Teacher t = find(id);
    User user = t.getUser();
    if (user == null || !"TEACHER".equals(user.getRole()))
      throw new IllegalArgumentException("Teacher not found");
    LocalDate exitDate =
        body.get("exit_date") == null ? LocalDate.now() : date(body.get("exit_date"));
    User replacement = null;
    if (body.get("replacement_user_id") != null) {
      replacement =
          users
              .findByIdAndOrganization_Id(
                  Integer.valueOf(String.valueOf(body.get("replacement_user_id"))),
                  current.organizationId())
              .orElseThrow(() -> new IllegalArgumentException("Replacement teacher not found"));
      if (!"TEACHER".equals(replacement.getRole()) || !replacement.isActive())
        throw new IllegalArgumentException("Replacement must be an active teacher");
    }
    int movedAssignments = 0, movedPeriods = 0;
    List<Map<String, Object>> clashes = new ArrayList<>();
    if (replacement != null) {
      for (var assignment : assignments.findForUser(user.getId(), current.organizationId())) {
        assignment.setUser(replacement);
        assignment.setUpdatedAt(Instant.now());
        assignments.save(assignment);
        movedAssignments++;
      }
      User replacementUser = replacement;
      Integer year =
          user.getOrganization().getCurrentAcademicYear() == null
              ? null
              : user.getOrganization().getCurrentAcademicYear().getId();
      if (year != null)
        for (var period :
            timetables.findAllByOrganization_IdAndAcademicYear_IdAndUser_Id(
                current.organizationId(), year, user.getId())) {
          if (period.getSpecificDate() != null && period.getSpecificDate().isBefore(exitDate))
            continue;
          boolean conflict =
              !timetables
                  .findConflicts(
                      current.organizationId(),
                      year,
                      period.getStandard().getId(),
                      period.getSpecificDate(),
                      period.getDayOfWeek(),
                      period.getStartTime(),
                      period.getEndTime(),
                      period.getId())
                  .stream()
                  .filter(
                      other ->
                          other.getUser() != null
                              && other.getUser().getId().equals(replacementUser.getId()))
                  .toList()
                  .isEmpty();
          if (conflict) {
            clashes.add(
                Map.of(
                    "period_id",
                    period.getId(),
                    "standard_id",
                    period.getStandard().getId(),
                    "day_of_week",
                    period.getDayOfWeek()));
            continue;
          }
          period.setUser(replacement);
          period.setUpdatedAt(Instant.now());
          timetables.save(period);
          movedPeriods++;
        }
    }
    t.setActive(false);
    t.setExitDate(exitDate);
    t.setExitReason(text(body.get("reason")));
    t.setExitedBy(current.requireUser(current.userId()));
    t.setReplacementUser(replacement);
    user.setActive(false);
    t.setUpdatedAt(Instant.now());
    teachers.save(t);
    users.save(user);
    Map<String, Object> result = new LinkedHashMap<>(view(t));
    result.put("assignments_moved", movedAssignments);
    result.put("assignments_merged", 0);
    result.put("periods_moved", movedPeriods);
    result.put("clashes", clashes);
    String message =
        clashes.isEmpty()
            ? "Teacher exited"
            : "Teacher exited. Some periods clash for the replacement and need reassigning.";
    return ApiResponseDto.success(message, result);
  }

  @Transactional
  public ApiResponseDto<?> rejoin(Integer id) {
    Teacher t = find(id);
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

  private Teacher find(Integer id) {
    return teachers
        .findByUser_IdAndOrganization_Id(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
  }

  private Map<String, Object> view(Teacher t) {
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

  private String text(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private LocalDate date(Object o) {
    if (o == null || String.valueOf(o).isBlank()) return null;
    return LocalDate.parse(String.valueOf(o).substring(0, 10));
  }
}
