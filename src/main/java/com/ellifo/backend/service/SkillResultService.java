package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SkillResultListQueryDto;
import com.ellifo.backend.dto.SkillResultRequestDto;
import com.ellifo.backend.dto.BulkSkillResultsRequestDto;
import com.ellifo.backend.dto.SkillResultPublishRequestDto;
import com.ellifo.backend.entity.Skill;
import com.ellifo.backend.entity.SkillResult;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.SkillRepository;
import com.ellifo.backend.repository.SkillResultRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.UserRepository;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SkillResultService {
  private final SkillResultRepository results;
  private final SkillRepository skills;
  private final StudentRepository students;
  private final UserRepository users;
  private final CurrentUserService currentUser;
  private final ObjectMapper objectMapper;

  @Transactional
  public ApiResponseDto<?> record(SkillResultRequestDto body) {
    Integer orgId = currentUser.organizationId();
    User user = currentUser.requireUser(currentUser.userId());
    Integer yearId = currentYearId(user);
    Integer studentId = number(body.getStudentId(), "student_id");
    Integer skillId = number(body.getSkillId(), "skill_id");
    Student student =
        students
            .findByIdAndOrganization_Id(studentId, orgId)
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));
    Skill skill =
        skills
            .findByIdAndOrganizationIdAndDeletedAtIsNull(skillId, orgId)
            .orElseThrow(() -> new IllegalArgumentException("Skill not found"));
    String term = java.util.Objects.toString(body.getTerm(), null);
    SkillResult result =
        term == null
            ? results
                .findFirstByOrganizationIdAndStudentIdAndSkillIdAndAcademicYearIdAndTermIsNullOrderByUpdatedAtDescIdDesc(
                    orgId, studentId, skillId, yearId)
                .orElseGet(SkillResult::new)
            : results
                .findByOrganizationIdAndStudentIdAndSkillIdAndAcademicYearIdAndTerm(
                    orgId, studentId, skillId, yearId, term)
                .orElseGet(SkillResult::new);
    boolean created = result.getId() == null;
    result.setOrganizationId(orgId);
    result.setStudentId(student.getId());
    result.setSkillId(skill.getId());
    result.setAcademicYearId(yearId);
    result.setTerm(term);
    result.setValue(body.getValue());
    result.setComment(body.getComment());
    result.setData(body.getData() == null || !body.getData().isObject()
        ? null : objectMapper.convertValue(body.getData(), Map.class));
    result.setRecordedBy(user.getId());
    result.setUpdatedAt(Instant.now());
    if (created) result.setCreatedAt(Instant.now());
    SkillResult saved = results.save(result);
    return ApiResponseDto.success(
        created ? "Skill result recorded" : "Skill result updated", toSkillResultResponse(saved, skill));
  }

  @Transactional
  public ApiResponseDto<?> bulkRecord(BulkSkillResultsRequestDto body) {
    List<SkillResultRequestDto> rows = body.getResults();
    if (rows == null || rows.isEmpty())
      throw new IllegalArgumentException("Results must be an array");
    Integer orgId = currentUser.organizationId();
    User user = currentUser.requireUser(currentUser.userId());
    Integer yearId = currentYearId(user);
    List<Integer> studentIds = rows.stream().map(SkillResultRequestDto::getStudentId).filter(Objects::nonNull).distinct().toList();
    List<Integer> skillIds = rows.stream().map(SkillResultRequestDto::getSkillId).filter(Objects::nonNull).distinct().toList();
    Map<Integer, Student> studentById = students.findAllByOrganization_IdAndIdIn(orgId, studentIds).stream()
        .collect(java.util.stream.Collectors.toMap(Student::getId, student -> student));
    Map<Integer, Skill> skillById = skills.findAllByOrganizationIdAndDeletedAtIsNull(orgId).stream()
        .filter(skill -> skillIds.contains(skill.getId()))
        .collect(java.util.stream.Collectors.toMap(Skill::getId, skill -> skill));
    if (studentById.size() != studentIds.size()) throw new IllegalArgumentException("Student not found");
    if (skillById.size() != skillIds.size()) throw new IllegalArgumentException("Skill not found");
    Map<String, SkillResult> existingByKey = results
        .findAllByOrganizationIdAndAcademicYearIdAndStudentIdInAndSkillIdIn(orgId, yearId, studentIds, skillIds)
        .stream().collect(java.util.stream.Collectors.toMap(
            result -> result.getStudentId() + ":" + result.getSkillId() + ":" + Objects.toString(result.getTerm(), ""),
            result -> result, (first, ignored) -> first));
    Instant now = Instant.now();
    Map<String, SkillResult> changedByKey = new LinkedHashMap<>();
    for (SkillResultRequestDto row : rows) {
      Student student = studentById.get(row.getStudentId());
      Skill skill = skillById.get(row.getSkillId());
      if (student == null || skill == null) throw new IllegalArgumentException("Student and skill are required");
      String term = java.util.Objects.toString(row.getTerm(), null);
      String key = row.getStudentId() + ":" + row.getSkillId() + ":" + Objects.toString(term, "");
      SkillResult result = existingByKey.getOrDefault(key, new SkillResult());
      if (result.getId() == null) result.setCreatedAt(now);
      result.setOrganizationId(orgId); result.setStudentId(student.getId()); result.setSkillId(skill.getId());
      result.setAcademicYearId(yearId); result.setTerm(term); result.setValue(row.getValue());
      result.setComment(row.getComment());
      result.setData(row.getData() == null || !row.getData().isObject()
          ? null : objectMapper.convertValue(row.getData(), Map.class));
      result.setRecordedBy(user.getId()); result.setUpdatedAt(now);
      existingByKey.put(key, result);
      changedByKey.put(key, result);
    }
    List<SkillResult> changed = new ArrayList<>(changedByKey.values());
    List<SkillResult> saved = results.saveAll(changed);
    return ApiResponseDto.success("Bulk skill results recorded successfully", saved.stream()
        .map(result -> toSkillResultResponse(result, skillById.get(result.getSkillId()))).toList())
        .withExtra("count", saved.size());
  }

  @Transactional
  public ApiResponseDto<?> publish(SkillResultPublishRequestDto body) {
    Integer orgId = currentUser.organizationId();
    Integer skillId = body.getSkillId();
    List<SkillResult> rows =
        skillId == null
            ? results.findAllByOrganizationId(orgId)
            : results.findAllByOrganizationId(orgId).stream()
                .filter(r -> skillId.equals(r.getSkillId()))
                .toList();
    boolean published = !Boolean.FALSE.equals(body.getPublished());
    rows.forEach(
        r -> {
          r.setPublished(published);
          r.setUpdatedAt(Instant.now());
        });
    results.saveAll(rows);
    return ApiResponseDto.success(
            "Skill results " + (published ? "published" : "unpublished") + " successfully", null)
        .withExtra("count", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(SkillResultListQueryDto query) {
    Integer orgId = currentUser.organizationId();
    User user = currentUser.requireUser(currentUser.userId());
    Integer yearId = currentYearId(user);
    if (query.getAcademicYearId() != null) yearId = query.getAcademicYearId();
    List<SkillResult> rows = resultsForViewer(query, orgId, user, yearId);
    Map<Integer, Skill> skillById = skills.findAllByOrganizationIdAndDeletedAtIsNull(orgId).stream()
        .collect(java.util.stream.Collectors.toMap(Skill::getId, skill -> skill));
    List<Map<String, Object>> data = filteredSkillResults(query, rows, skillById).stream()
        .map(row -> toSkillResultResponse(row, skillById.get(row.getSkillId())))
        .toList();
    return ApiResponseDto.success(data);
  }

  /** Loads only the result rows visible to the current student, parent, or staff user. */
  private List<SkillResult> resultsForViewer(
      SkillResultListQueryDto query, Integer organizationId, User user, Integer academicYearId) {
    String role = currentUser.role();
    if ("STUDENT".equals(role)) {
      Integer studentId = students.findFirstByOrganization_IdAndEmailIgnoreCase(
          organizationId, user.getEmail()).map(Student::getId).orElse(null);
      return studentId == null
          ? List.of()
          : results.findAllByOrganizationIdAndStudentIdAndAcademicYearIdAndPublishedTrueOrderByCreatedAtDesc(
              organizationId, studentId, academicYearId);
    }
    if ("PARENT".equals(role)) {
      List<Integer> childIds = students.findAllByOrganization_IdAndParentEmailIgnoreCase(
          organizationId, user.getEmail()).stream().map(Student::getId).toList();
      if (childIds.isEmpty()) return List.of();
      Set<Integer> childIdSet = new HashSet<>(childIds);
      return results.findAllByOrganizationIdAndAcademicYearIdAndPublishedTrueOrderByCreatedAtDesc(
              organizationId, academicYearId).stream()
          .filter(row -> childIdSet.contains(row.getStudentId()))
          .toList();
    }
    List<SkillResult> staffRows =
        results.findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(organizationId, academicYearId);
    return query.getStudentId() == null
        ? staffRows
        : staffRows.stream().filter(row -> query.getStudentId().equals(row.getStudentId())).toList();
  }

  /** Applies skill, term, class, and subject filters using a single preloaded skill map. */
  private List<SkillResult> filteredSkillResults(
      SkillResultListQueryDto query, List<SkillResult> rows, Map<Integer, Skill> skillById) {
    return rows.stream()
        .filter(row -> query.getSkillId() == null || query.getSkillId().equals(row.getSkillId()))
        .filter(row -> query.getTerm() == null || query.getTerm().isBlank()
            || query.getTerm().equals(row.getTerm()))
        .filter(row -> {
          if (query.getStandardId() == null && query.getSubjectId() == null) return true;
          Skill skill = skillById.get(row.getSkillId());
          return skill != null
              && (query.getStandardId() == null || query.getStandardId().equals(skill.getStandardId()))
              && (query.getSubjectId() == null || query.getSubjectId().equals(skill.getSubjectId()));
        })
        .filter(row -> skillById.containsKey(row.getSkillId()))
        .toList();
  }

  private Map<String, Object> toSkillResultResponse(SkillResult row, Skill skill) {
    Map<String, Object> skillView = new LinkedHashMap<>();
    skillView.put("id", skill.getId());
    skillView.put("name", skill.getName());
    skillView.put("type", skill.getType());
    skillView.put("standard_id", skill.getStandardId());
    skillView.put("subject_id", skill.getSubjectId());
    skillView.put("organization_id", skill.getOrganizationId());
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", row.getId());
    view.put("student_id", row.getStudentId());
    view.put("skill_id", row.getSkillId());
    view.put("academic_year_id", row.getAcademicYearId());
    view.put("organization_id", row.getOrganizationId());
    view.put("term", row.getTerm());
    view.put("value", row.getValue());
    view.put("data", row.getData());
    view.put("comment", row.getComment());
    view.put("is_published", row.isPublished());
    view.put("recorded_by", row.getRecordedBy());
    view.put("created_at", row.getCreatedAt());
    view.put("updated_at", row.getUpdatedAt());
    view.put("Skill", skillView);
    return view;
  }

  private Integer currentYearId(User user) {
    Integer id = currentUser.academicYearId();
    if (id == null) throw new IllegalStateException("Organization has no current academic year");
    return id;
  }

  private Integer number(Object value, String name) {
    try {
      return Integer.valueOf(String.valueOf(value));
    } catch (Exception e) {
      throw new IllegalArgumentException(name + " is required and must be numeric");
    }
  }


  private String string(Object value) {
    return value == null ? null : String.valueOf(value);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> objectMap(Object value) {
    return value instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
  }
}
