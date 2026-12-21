package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.RequiresPermission;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TeacherStandardSubjectService {
  private final CurrentUserService currentUserService;
  private final TeacherStandardSubjectRepository assignmentRepository;
  private final UserService userService;
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final AcademicYearService academicYearService;

  @RequiresPermission(value = "VIEW_TEACHER_ASSIGNMENT", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> listForCurrentOrganization() {
    Integer organizationId = currentUserService.organizationId();
    var data =
        assignmentRepository.findAllByOrganization_Id(organizationId).stream()
            .map(
                assignment -> {
                  Map<String, Object> item = assignmentMap(assignment);
                  item.put(
                      "teacher_name",
                      assignment.getUser().getFirstName()
                          + " "
                          + assignment.getUser().getLastName());
                  item.put("teacher_email", assignment.getUser().getEmail());
                  item.put("created_at", assignment.getCreatedAt());
                  item.put("updated_at", assignment.getUpdatedAt());
                  if (assignment.getStandard() != null) {
                    Map<String, Object> standard = new LinkedHashMap<>();
                    standard.put("id", assignment.getStandard().getId());
                    standard.put("class_name", assignment.getStandard().getClassName());
                    standard.put("section", assignment.getStandard().getSection());
                    standard.put("stream", assignment.getStandard().getStream());
                    standard.put("room_name", assignment.getStandard().getRoomName());
                    item.put("Standard", standard);
                  }
                  if (assignment.getSubject() != null) {
                    Map<String, Object> subject = new LinkedHashMap<>();
                    subject.put("id", assignment.getSubject().getId());
                    subject.put("name", assignment.getSubject().getName());
                    subject.put("code", assignment.getSubject().getCode());
                    subject.put("is_elective", assignment.getSubject().isElective());
                    item.put("Subject", subject);
                  }
                  return item;
                })
            .toList();
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> listForUser() {
    Integer org = currentUserService.organizationId(), userId = currentUserService.userId();
    return ApiResponseDto.success(
        assignmentRepository.findForUser(userId, org).stream().map(this::assignmentMap).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> getById(Integer id) {
    var assignment =
        assignmentRepository
            .findScoped(id, currentUserService.organizationId())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Teacher assignment not found"));
    return ApiResponseDto.success(assignmentMap(assignment));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> update(Integer id, Map<String, Object> body) {
    Integer org = currentUserService.organizationId();
    var assignment =
        assignmentRepository
            .findScoped(id, org)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Teacher assignment not found"));
    Integer teacherId = integer(body.get("user_id"));
    if (teacherId != null) assignment.setUser(userService.requireInOrganization(teacherId, org));
    Integer standardId =
        body.containsKey("standard_id")
            ? integer(body.get("standard_id"))
            : assignment.getStandard() == null ? null : assignment.getStandard().getId();
    Integer subjectId =
        body.containsKey("subject_id")
            ? integer(body.get("subject_id"))
            : assignment.getSubject() == null ? null : assignment.getSubject().getId();
    assignment.setStandard(
        standardId == null ? null : standardService.requireInOrganization(standardId, org));
    assignment.setSubject(
        subjectId == null ? null : subjectService.requireInOrganization(subjectId, org));
    if (body.containsKey("type")) {
      String type = text(body.get("type"));
      if (type == null)
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "type is required");
      assignment.setType(type.toUpperCase());
    }
    if (body.containsKey("class_teacher"))
      assignment.setClassTeacher(Boolean.parseBoolean(String.valueOf(body.get("class_teacher"))));
    assignment.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Teacher assignment updated", assignmentMap(assignmentRepository.save(assignment)));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> delete(Integer id) {
    var assignment =
        assignmentRepository
            .findScoped(id, currentUserService.organizationId())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Teacher assignment not found"));
    assignmentRepository.delete(assignment);
    return ApiResponseDto.success("Teacher assignment deleted", Map.of("id", id));
  }

  @RequiresPermission("ADD_TEACHER_ASSIGNMENT")
  @Transactional
  public ResponseEntity<ApiResponseDto<Map<String, Object>>> create(
      Integer actorId, Map<String, Object> request) {
    User actor = currentUserService.requireUser(actorId);
    Integer organizationId = currentUserService.organizationId();
    Integer teacherId = integer(request.get("user_id"));
    String type = text(request.get("type"));
    if (teacherId == null || type == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "user_id and type are required");
    }

    User teacher = userService.requireInOrganization(teacherId, organizationId);
    if (!teacher.isActive()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "This teacher has exited and cannot be assigned");
    }

    Integer standardId = integer(request.get("standard_id"));
    Integer subjectId = integer(request.get("subject_id"));
    var standard =
        standardId == null
            ? null
            : standardService.requireInOrganization(standardId, organizationId);
    var subject =
        subjectId == null ? null : subjectService.requireInOrganization(subjectId, organizationId);
    Integer yearId =
        actor.getOrganization().getCurrentAcademicYear() == null
            ? null
            : actor.getOrganization().getCurrentAcademicYear().getId();
    var academicYear =
        yearId == null
            ? null
            : academicYearService.findInOrganization(yearId, organizationId).orElse(null);
    boolean classTeacher =
        Boolean.parseBoolean(String.valueOf(request.getOrDefault("class_teacher", false)));
    String normalizedType = type.toUpperCase();

    var existing =
        assignmentRepository.findAllByOrganization_Id(organizationId).stream()
            .filter(
                item ->
                    item.getUser().getId().equals(teacherId)
                        && item.getType().equalsIgnoreCase(normalizedType)
                        && sameId(item.getStandard(), standardId)
                        && sameId(item.getSubject(), subjectId)
                        && sameId(item.getAcademicYear(), yearId))
            .findFirst();
    if (existing.isPresent()) {
      return ResponseEntity.ok(
          ApiResponseDto.success("Assignment already exists", assignmentMap(existing.get())));
    }

    TeacherStandardSubject assignment = new TeacherStandardSubject();
    assignment.setUser(teacher);
    assignment.setOrganization(actor.getOrganization());
    assignment.setType(normalizedType);
    assignment.setStandard(standard);
    assignment.setSubject(subject);
    assignment.setAcademicYear(academicYear);
    assignment.setClassTeacher(classTeacher);
    assignment.setCreatedAt(Instant.now());
    assignment.setUpdatedAt(Instant.now());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            ApiResponseDto.success(
                "Assignment created", assignmentMap(assignmentRepository.save(assignment))));
  }

  private Map<String, Object> assignmentMap(TeacherStandardSubject assignment) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("id", assignment.getId());
    data.put("user_id", assignment.getUser().getId());
    data.put("organization_id", assignment.getOrganization().getId());
    data.put("type", assignment.getType());
    data.put(
        "standard_id", assignment.getStandard() == null ? null : assignment.getStandard().getId());
    data.put(
        "subject_id", assignment.getSubject() == null ? null : assignment.getSubject().getId());
    data.put(
        "academic_year_id",
        assignment.getAcademicYear() == null ? null : assignment.getAcademicYear().getId());
    data.put("class_teacher", assignment.isClassTeacher());
    return data;
  }

  private boolean sameId(Object relation, Integer id) {
    if (relation == null) return id == null;
    if (relation instanceof com.ellifo.backend.entity.Standard standard)
      return standard.getId().equals(id);
    if (relation instanceof com.ellifo.backend.entity.Subject subject)
      return subject.getId().equals(id);
    if (relation instanceof com.ellifo.backend.entity.AcademicYear year)
      return year.getId().equals(id);
    return false;
  }

  private Integer integer(Object value) {
    if (value instanceof Number number) return number.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  private String text(Object value) {
    return value == null || value.toString().isBlank() ? null : value.toString().trim();
  }
}
