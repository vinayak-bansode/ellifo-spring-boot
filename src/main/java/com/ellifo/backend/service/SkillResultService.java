package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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

  @Transactional
  public ApiResponseDto<?> record(Map<String, Object> body) {
    Integer orgId = currentUser.organizationId();
    User user = currentUser.requireUser(currentUser.userId());
    Integer yearId = currentYearId(user);
    Integer studentId = number(body.get("student_id"), "student_id");
    Integer skillId = number(body.get("skill_id"), "skill_id");
    Student student =
        students
            .findByIdAndOrganization_Id(studentId, orgId)
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));
    Skill skill =
        skills
            .findByIdAndOrganizationIdAndDeletedAtIsNull(skillId, orgId)
            .orElseThrow(() -> new IllegalArgumentException("Skill not found"));
    String term = clean(body.get("term"));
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
    result.setValue(string(body.get("value")));
    result.setComment(string(body.get("comment")));
    result.setData(objectMap(body.get("data")));
    result.setRecordedBy(user.getId());
    result.setUpdatedAt(Instant.now());
    if (created) result.setCreatedAt(Instant.now());
    SkillResult saved = results.save(result);
    return ApiResponseDto.success(
        created ? "Skill result recorded" : "Skill result updated", view(saved, skill));
  }

  @Transactional
  public ApiResponseDto<?> bulkRecord(Map<String, Object> body) {
    Object raw = body.get("results");
    if (!(raw instanceof List<?> rows))
      throw new IllegalArgumentException("Results must be an array");
    Integer orgId = currentUser.organizationId();
    User user = currentUser.requireUser(currentUser.userId());
    Integer yearId = currentYearId(user);
    for (Object rawRow : rows) {
      if (!(rawRow instanceof Map<?, ?> row))
        throw new IllegalArgumentException("Each result must be an object");
      Map<String, Object> copy = new HashMap<>();
      row.forEach((k, v) -> copy.put(String.valueOf(k), v));
      copy.put("academic_year_id", yearId);
      // Keep the same validation and upsert behavior as a single record.
      record(copy);
    }
    return ApiResponseDto.success("Bulk skill results recorded successfully", null);
  }

  @Transactional
  public ApiResponseDto<?> publish(Map<String, Object> body) {
    Integer orgId = currentUser.organizationId();
    Integer skillId =
        body.get("skill_id") == null ? null : number(body.get("skill_id"), "skill_id");
    List<SkillResult> rows =
        skillId == null
            ? results.findAllByOrganizationId(orgId)
            : results.findAllByOrganizationId(orgId).stream()
                .filter(r -> skillId.equals(r.getSkillId()))
                .toList();
    boolean published = !Boolean.FALSE.equals(body.get("is_published"));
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
  public ApiResponseDto<?> list(Map<String, String> query) {
    Integer orgId = currentUser.organizationId();
    User user = currentUser.requireUser(currentUser.userId());
    Integer yearId = currentYearId(user);
    if (query.containsKey("academic_year_id") && !query.get("academic_year_id").isBlank())
      yearId = Integer.valueOf(query.get("academic_year_id"));
    String role = currentUser.role();
    List<SkillResult> rows;
    if ("STUDENT".equals(role)) {
      Integer sid =
          students
              .findFirstByOrganization_IdAndEmailIgnoreCase(orgId, user.getEmail())
              .map(Student::getId)
              .orElse(null);
      rows =
          sid == null
              ? List.of()
              : results
                  .findAllByOrganizationIdAndStudentIdAndAcademicYearIdAndPublishedTrueOrderByCreatedAtDesc(
                      orgId, sid, yearId);
    } else if ("PARENT".equals(role)) {
      List<Integer> childIds =
          students.findAllByOrganization_IdAndParentEmailIgnoreCase(orgId, user.getEmail()).stream()
              .map(Student::getId)
              .toList();
      rows =
          childIds.isEmpty()
              ? List.of()
              : results
                  .findAllByOrganizationIdAndAcademicYearIdAndPublishedTrueOrderByCreatedAtDesc(
                      orgId, yearId)
                  .stream()
                  .filter(r -> childIds.contains(r.getStudentId()))
                  .toList();
    } else {
      rows = results.findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(orgId, yearId);
      if (query.get("student_id") != null) {
        Integer sid = Integer.valueOf(query.get("student_id"));
        rows = rows.stream().filter(r -> sid.equals(r.getStudentId())).toList();
      }
    }
    if (query.get("skill_id") != null) {
      Integer sid = Integer.valueOf(query.get("skill_id"));
      rows = rows.stream().filter(r -> sid.equals(r.getSkillId())).toList();
    }
    if (query.get("term") != null && !query.get("term").isBlank())
      rows = rows.stream().filter(r -> query.get("term").equals(r.getTerm())).toList();
    Integer standardId =
        query.get("standard_id") == null ? null : Integer.valueOf(query.get("standard_id"));
    Integer subjectId =
        query.get("subject_id") == null ? null : Integer.valueOf(query.get("subject_id"));
    if (standardId != null || subjectId != null)
      rows =
          rows.stream()
              .filter(
                  r ->
                      skills
                          .findByIdAndOrganizationIdAndDeletedAtIsNull(r.getSkillId(), orgId)
                          .map(
                              s ->
                                  (standardId == null || standardId.equals(s.getStandardId()))
                                      && (subjectId == null || subjectId.equals(s.getSubjectId())))
                          .orElse(false))
              .toList();
    List<Map<String, Object>> data =
        rows.stream()
            .map(
                r ->
                    skills
                        .findByIdAndOrganizationIdAndDeletedAtIsNull(r.getSkillId(), orgId)
                        .map(s -> view(r, s))
                        .orElse(null))
            .filter(Objects::nonNull)
            .toList();
    return ApiResponseDto.success(data);
  }

  private Map<String, Object> view(SkillResult row, Skill skill) {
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
    Integer id =
        user.getOrganization().getCurrentAcademicYear() == null
            ? null
            : user.getOrganization().getCurrentAcademicYear().getId();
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

  private String clean(Object value) {
    String s = string(value);
    return s == null || s.isBlank() ? null : s.trim();
  }

  private String string(Object value) {
    return value == null ? null : String.valueOf(value);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> objectMap(Object value) {
    return value instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
  }
}
