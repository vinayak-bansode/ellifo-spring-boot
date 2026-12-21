package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Skill;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.SkillRepository;
import com.ellifo.backend.repository.SkillResultRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SkillService {
  private static final List<String> TYPES = List.of("Alphabetic", "Behavior", "Numeric");
  private static final List<String> LEVELS = List.of("School", "Class", "Subject");

  private final SkillRepository skills;
  private final SkillResultRepository results;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final OrganizationRepository organizations;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final TeacherStandardSubjectRepository teacherAssignments;
  private final CurrentUserService current;

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> body) {
    Integer organizationId = current.organizationId();
    String name = requiredText(body.get("name"), "Skill name is required");
    String type = text(body.get("type"), "Numeric");
    String level = text(body.get("level"), "School");
    validateTypeAndLevel(type, level);
    Integer standardId = integer(body.get("standard_id"));
    Integer subjectId = integer(body.get("subject_id"));
    validateScope(organizationId, level, standardId, subjectId);

    Skill skill = new Skill();
    skill.setOrganizationId(organizationId);
    skill.setName(name);
    skill.setType(type);
    skill.setLevel(level);
    skill.setStandardId("School".equals(level) ? null : standardId);
    skill.setSubjectId("Subject".equals(level) ? subjectId : null);
    skill.setDescription(textOrNull(body.get("description")));
    skill.setOptions(options(body.get("options")));
    skill.setActive(bool(body.get("is_active"), true));
    skill.setPublished(bool(body.get("is_published"), false));
    skill.setCreatedAt(Instant.now());
    skill.setUpdatedAt(Instant.now());
    assertWriteScope("ADD_SKILL", level, skill.getStandardId(), skill.getSubjectId());
    ensureUnique(skill, null);
    Skill saved = skills.save(skill);
    return ApiResponseDto.success("Skill created successfully", map(saved));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> all(Map<String, String> query) {
    Integer organizationId = current.organizationId();
    Integer standardId = integer(query.get("standard_id"));
    Integer subjectId = integer(query.get("subject_id"));
    String search = textOrNull(query.get("search"));
    String type = textOrNull(query.get("type"));
    String level = textOrNull(query.get("level"));
    String activeFilter = query.get("is_active");
    Integer academicYearId = integer(query.get("academic_year_id"));
    if (academicYearId == null) {
      academicYearId =
          organizations
              .findById(organizationId)
              .map(
                  organization ->
                      organization.getCurrentAcademicYear() == null
                          ? null
                          : organization.getCurrentAcademicYear().getId())
              .orElse(null);
    }
    List<Integer> yearStandardIds =
        academicYearId == null || standardId != null
            ? List.of()
            : standards
                .findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId)
                .stream()
                .map(row -> row.getId())
                .toList();
    List<Integer> learnerStandardIds = learnerStandardIds(organizationId, academicYearId);
    String role = current.role();
    boolean learner = "STUDENT".equals(role) || "PARENT".equals(role);
    SkillVisibility visibility =
        learner ? SkillVisibility.allAccess() : staffVisibility(organizationId, academicYearId);

    List<Map<String, Object>> data =
        skills.findAllByOrganizationIdAndDeletedAtIsNull(organizationId).stream()
            .filter(
                skill ->
                    search == null
                        || skill
                            .getName()
                            .toLowerCase(Locale.ROOT)
                            .contains(search.toLowerCase(Locale.ROOT)))
            .filter(skill -> type == null || type.equals(skill.getType()))
            .filter(skill -> level == null || level.equals(skill.getLevel()))
            .filter(
                skill -> standardId == null || Objects.equals(standardId, skill.getStandardId()))
            .filter(skill -> subjectId == null || Objects.equals(subjectId, skill.getSubjectId()))
            .filter(
                skill ->
                    activeFilter == null || Boolean.parseBoolean(activeFilter) == skill.isActive())
            .filter(
                skill ->
                    yearStandardIds.isEmpty()
                        || skill.getStandardId() == null
                        || yearStandardIds.contains(skill.getStandardId()))
            .filter(
                skill ->
                    !learner
                        || (!learnerStandardIds.isEmpty()
                            && skill.isActive()
                            && skill.isPublished()
                            && (skill.getStandardId() == null
                                || learnerStandardIds.contains(skill.getStandardId()))))
            .filter(skill -> learner || visibility.allows(skill))
            .sorted(
                Comparator.comparing(Skill::getLevel)
                    .thenComparing(Skill::getName, String.CASE_INSENSITIVE_ORDER))
            .map(this::map)
            .toList();
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(map(requireSkill(id)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> body) {
    Integer organizationId = current.organizationId();
    Skill skill = requireSkill(id);
    String level =
        body.containsKey("level") ? text(body.get("level"), skill.getLevel()) : skill.getLevel();
    String type =
        body.containsKey("type") ? text(body.get("type"), skill.getType()) : skill.getType();
    validateTypeAndLevel(type, level);
    Integer standardId =
        body.containsKey("standard_id") ? integer(body.get("standard_id")) : skill.getStandardId();
    Integer subjectId =
        body.containsKey("subject_id") ? integer(body.get("subject_id")) : skill.getSubjectId();
    validateScope(organizationId, level, standardId, subjectId);

    if (body.containsKey("name"))
      skill.setName(requiredText(body.get("name"), "Skill name is required"));
    skill.setType(type);
    skill.setLevel(level);
    skill.setStandardId("School".equals(level) ? null : standardId);
    skill.setSubjectId("Subject".equals(level) ? subjectId : null);
    if (body.containsKey("description")) skill.setDescription(textOrNull(body.get("description")));
    if (body.containsKey("options")) skill.setOptions(options(body.get("options")));
    if (body.containsKey("is_active"))
      skill.setActive(bool(body.get("is_active"), skill.isActive()));
    if (body.containsKey("is_published")) skill.setPublished(bool(body.get("is_published"), false));
    assertWriteScope("EDIT_SKILL", level, skill.getStandardId(), skill.getSubjectId());
    skill.setUpdatedAt(Instant.now());
    ensureUnique(skill, id);
    return ApiResponseDto.success("Skill updated successfully", map(skills.save(skill)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Skill skill = requireSkill(id);
    assertWriteScope("DELETE_SKILL", skill.getLevel(), skill.getStandardId(), skill.getSubjectId());
    if (results.existsBySkillId(id)) {
      skill.setDeletedAt(Instant.now());
      skill.setActive(false);
      skills.save(skill);
      return ApiResponseDto.success("Skill soft-deleted as it has existing results");
    }
    skills.delete(skill);
    return ApiResponseDto.success("Skill deleted successfully");
  }

  private Skill requireSkill(Integer id) {
    return skills
        .findByIdAndOrganizationIdAndDeletedAtIsNull(id, current.organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Skill not found"));
  }

  private void validateScope(
      Integer organizationId, String level, Integer standardId, Integer subjectId) {
    if ("School".equals(level)) return;
    if (standardId == null
        || standards.findByIdAndOrganization_Id(standardId, organizationId).isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A valid standard_id is required for this skill level");
    }
    if ("Subject".equals(level)) {
      if (subjectId == null
          || subjects.findByIdAndOrganization_Id(subjectId, organizationId).isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "A valid subject_id is required for subject-level skills");
      }
    }
  }

  private List<Integer> learnerStandardIds(Integer organizationId, Integer academicYearId) {
    String role = current.role();
    if (!"STUDENT".equals(role) && !"PARENT".equals(role)) return List.of();
    var user = current.requireUser(current.userId());
    List<Integer> studentIds = new ArrayList<>();
    if ("STUDENT".equals(role)) {
      students
          .findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, user.getEmail())
          .ifPresent(student -> studentIds.add(student.getId()));
    } else {
      students.findAllByOrganization_Id(organizationId).stream()
          .filter(
              student ->
                  same(user.getEmail(), student.getParentEmail())
                      || same(user.getEmail(), student.getFatherEmail())
                      || same(user.getEmail(), student.getMotherEmail())
                      || samePhone(user.getPhone(), student.getParentPhone())
                      || samePhone(user.getPhone(), student.getFatherPhone())
                      || samePhone(user.getPhone(), student.getMotherPhone()))
          .forEach(student -> studentIds.add(student.getId()));
    }
    return studentIds.stream()
        .flatMap(
            studentId ->
                enrollments
                    .findAllByStudent_IdAndOrganization_IdOrderByIdDesc(studentId, organizationId)
                    .stream())
        .filter(
            enrollment ->
                academicYearId == null
                    || enrollment.getAcademicYear() != null
                        && academicYearId.equals(enrollment.getAcademicYear().getId()))
        .map(enrollment -> enrollment.getStandard().getId())
        .distinct()
        .toList();
  }

  private void assertWriteScope(
      String action, String level, Integer standardId, Integer subjectId) {
    if ("ADMIN".equals(current.role())) return;
    var authentication =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (!(authentication
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                jwt)) {
      throw new org.springframework.security.access.AccessDeniedException(
          "A validated JWT is required");
    }
    Object rawPermissions = jwt.getToken().getClaims().get("permissions");
    List<?> permissions = rawPermissions instanceof List<?> list ? list : List.of();
    String direct = action.toUpperCase(Locale.ROOT);
    if (permissions.stream().anyMatch(value -> direct.equals(permissionName(value)))) return;

    boolean classScope =
        permissions.stream()
            .anyMatch(
                value ->
                    List.of(
                            direct + "_CLASS_SCOPE",
                            direct + "_STANDARD_LEVEL",
                            direct + "_CLASS_LEVEL")
                        .contains(permissionName(value)));
    boolean subjectScope =
        permissions.stream()
            .anyMatch(
                value ->
                    List.of(direct + "_SUBJECT_SCOPE", direct + "_SUBJECT_LEVEL")
                        .contains(permissionName(value)));
    if ("School".equals(level) || standardId == null || (!classScope && !subjectScope)) {
      throw new org.springframework.security.access.AccessDeniedException(
          "Not authorized to manage a skill at this level");
    }

    Integer yearId =
        organizations
            .findById(current.organizationId())
            .map(
                org ->
                    org.getCurrentAcademicYear() == null
                        ? null
                        : org.getCurrentAcademicYear().getId())
            .orElse(null);
    boolean assigned =
        teacherAssignments.findForUser(current.userId(), current.organizationId()).stream()
            .filter(
                assignment ->
                    assignment.getStandard() != null
                        && standardId.equals(assignment.getStandard().getId()))
            .filter(
                assignment ->
                    yearId == null
                        || assignment.getAcademicYear() == null
                        || yearId.equals(assignment.getAcademicYear().getId()))
            .anyMatch(
                assignment ->
                    classScope
                        || "SUBJECT_TEACHER".equals(assignment.getType())
                            && (subjectId == null
                                || assignment.getSubject() != null
                                    && subjectId.equals(assignment.getSubject().getId())));
    if (!assigned)
      throw new org.springframework.security.access.AccessDeniedException(
          "Not authorized for this class or subject");
  }

  private String permissionName(Object value) {
    if (value instanceof String text) return text.trim().toUpperCase(Locale.ROOT);
    if (value instanceof Map<?, ?> map) {
      for (String key : List.of("permission", "name", "key")) {
        Object candidate = map.get(key);
        if (candidate instanceof String text) return text.trim().toUpperCase(Locale.ROOT);
      }
    }
    return "";
  }

  private SkillVisibility staffVisibility(Integer organizationId, Integer academicYearId) {
    if ("ADMIN".equals(current.role())) return SkillVisibility.allAccess();
    var authentication =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (!(authentication
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                jwt)) {
      return SkillVisibility.schoolOnlyAccess();
    }
    Object raw = jwt.getToken().getClaims().get("permissions");
    List<?> permissions = raw instanceof List<?> list ? list : List.of();
    if (permissions.stream().anyMatch(value -> "VIEW_SKILL".equals(permissionName(value)))) {
      return SkillVisibility.allAccess();
    }
    boolean classScope =
        permissions.stream()
            .anyMatch(
                value ->
                    List.of(
                            "VIEW_SKILL_CLASS_SCOPE",
                            "VIEW_SKILL_STANDARD_LEVEL",
                            "VIEW_SKILL_CLASS_LEVEL")
                        .contains(permissionName(value)));
    boolean subjectScope =
        permissions.stream()
            .anyMatch(
                value ->
                    List.of("VIEW_SKILL_SUBJECT_SCOPE", "VIEW_SKILL_SUBJECT_LEVEL")
                        .contains(permissionName(value)));
    if (!classScope && !subjectScope) return SkillVisibility.schoolOnlyAccess();

    List<com.ellifo.backend.entity.TeacherStandardSubject> assignments =
        teacherAssignments.findForUser(current.userId(), organizationId).stream()
            .filter(
                assignment ->
                    academicYearId == null
                        || assignment.getAcademicYear() == null
                        || academicYearId.equals(assignment.getAcademicYear().getId()))
            .filter(assignment -> !subjectScope || "SUBJECT_TEACHER".equals(assignment.getType()))
            .toList();
    List<Integer> standardIds =
        assignments.stream()
            .filter(a -> a.getStandard() != null)
            .map(a -> a.getStandard().getId())
            .distinct()
            .toList();
    List<Integer> subjectIds =
        assignments.stream()
            .filter(a -> a.getSubject() != null)
            .map(a -> a.getSubject().getId())
            .distinct()
            .toList();
    return new SkillVisibility(false, false, standardIds, subjectScope ? subjectIds : null);
  }

  private record SkillVisibility(
      boolean unrestricted,
      boolean schoolOnly,
      List<Integer> standardIds,
      List<Integer> subjectIds) {
    private static SkillVisibility allAccess() {
      return new SkillVisibility(true, false, List.of(), null);
    }

    private static SkillVisibility schoolOnlyAccess() {
      return new SkillVisibility(false, true, List.of(), null);
    }

    private boolean allows(Skill skill) {
      if (unrestricted) return true;
      if (skill.getStandardId() == null) return true;
      if (schoolOnly || !standardIds.contains(skill.getStandardId())) return false;
      return subjectIds == null
          || skill.getSubjectId() == null
          || subjectIds.contains(skill.getSubjectId());
    }
  }

  private boolean same(String first, String second) {
    return first != null && second != null && first.trim().equalsIgnoreCase(second.trim());
  }

  private boolean samePhone(String first, String second) {
    if (first == null || second == null) return false;
    String left = first.replaceAll("\\D", "");
    String right = second.replaceAll("\\D", "");
    return left.length() >= 10
        && right.length() >= 10
        && left.substring(left.length() - 10).equals(right.substring(right.length() - 10));
  }

  private void validateTypeAndLevel(String type, String level) {
    if (!TYPES.contains(type))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid skill type");
    if (!LEVELS.contains(level))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid skill level");
  }

  private void ensureUnique(Skill skill, Integer excludeId) {
    boolean duplicate =
        skills.findAllByOrganizationIdAndDeletedAtIsNull(skill.getOrganizationId()).stream()
            .anyMatch(
                existing ->
                    !Objects.equals(existing.getId(), excludeId)
                        && existing.getName().equalsIgnoreCase(skill.getName())
                        && existing.getLevel().equals(skill.getLevel())
                        && Objects.equals(existing.getStandardId(), skill.getStandardId())
                        && Objects.equals(existing.getSubjectId(), skill.getSubjectId()));
    if (duplicate)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Skill name already exists");
  }

  private Map<String, Object> map(Skill skill) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", skill.getId());
    row.put("organization_id", skill.getOrganizationId());
    row.put("name", skill.getName());
    row.put("type", skill.getType());
    row.put("level", skill.getLevel());
    row.put("standard_id", skill.getStandardId());
    row.put("subject_id", skill.getSubjectId());
    row.put("description", skill.getDescription());
    row.put("options", skill.getOptions());
    row.put("is_active", skill.isActive());
    row.put("is_published", skill.isPublished());
    row.put("created_at", skill.getCreatedAt());
    row.put("updated_at", skill.getUpdatedAt());
    return row;
  }

  private List<Map<String, Object>> options(Object value) {
    if (value == null) return null;
    if (!(value instanceof List<?> list)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "options must be a list");
    }
    List<Map<String, Object>> normalized = new ArrayList<>();
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> option)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Each skill option must be an object");
      }
      Object key = option.get("key");
      Object label = option.get("label");
      if (key == null || label == null || label.toString().isBlank()) continue;
      normalized.add(Map.of("key", key.toString(), "label", label.toString().trim()));
    }
    return normalized;
  }

  private boolean bool(Object value, boolean fallback) {
    return value == null
        ? fallback
        : value instanceof Boolean bool ? bool : Boolean.parseBoolean(value.toString());
  }

  private Integer integer(Object value) {
    if (value == null || value.toString().isBlank()) return null;
    try {
      return Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid numeric filter");
    }
  }

  private String text(Object value, String fallback) {
    String result = textOrNull(value);
    return result == null ? fallback : result;
  }

  private String requiredText(Object value, String message) {
    String result = textOrNull(value);
    if (result == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    return result;
  }

  private String textOrNull(Object value) {
    return value == null || value.toString().isBlank() ? null : value.toString().trim();
  }
}
