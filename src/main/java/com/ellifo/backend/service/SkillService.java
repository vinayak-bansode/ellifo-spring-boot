package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SkillListQueryDto;
import com.ellifo.backend.dto.SkillRequestDto;
import com.ellifo.backend.dto.SkillOptionRequestDto;
import com.ellifo.backend.constants.SkillLevel;
import com.ellifo.backend.constants.SkillType;
import com.ellifo.backend.entity.Skill;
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
  private final SkillRepository skills;
  private final SkillResultRepository results;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final TeacherStandardSubjectRepository teacherAssignments;
  private final CurrentUserService current;

  @Transactional
  public ApiResponseDto<?> create(SkillRequestDto body) {
    Integer organizationId = current.organizationId();
    String name = body.getName();
    SkillType type = body.getType();
    SkillLevel level = body.getLevel();
    validateTypeAndLevel(type, level);
    Integer standardId = body.getStandardId();
    Integer subjectId = body.getSubjectId();
    validateScope(organizationId, level.name(), standardId, subjectId);

    Skill skill = new Skill();
    skill.setOrganizationId(organizationId);
    skill.setName(name);
    skill.setType(type);
    skill.setLevel(level);
    skill.setStandardId(level == SkillLevel.School ? null : standardId);
    skill.setSubjectId(level == SkillLevel.Subject ? subjectId : null);
    skill.setDescription(textOrNull(body.getDescription()));
    skill.setOptions(options(body.getOptions()));
    skill.setActive(body.getActive() == null || body.getActive());
    skill.setPublished(Boolean.TRUE.equals(body.getPublished()));
    skill.setCreatedAt(Instant.now());
    skill.setUpdatedAt(Instant.now());
    assertWriteScope("ADD_SKILL", level.name(), skill.getStandardId(), skill.getSubjectId());
    ensureUnique(skill, null);
    Skill saved = skills.save(skill);
    return ApiResponseDto.success("Skill created successfully", toSkillResponse(saved));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> all(SkillListQueryDto query) {
    Integer organizationId = current.organizationId();
    Integer standardId = query.getStandardId();
    Integer subjectId = query.getSubjectId();
    String search = textOrNull(query.getSearch());
    String type = textOrNull(query.getType());
    String level = textOrNull(query.getLevel());
    Boolean activeFilter = query.getActive();
    Integer academicYearId = query.getAcademicYearId();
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
    List<Skill> matchingSkills = matchingSkills(
        organizationId, search, type, level, standardId, subjectId, activeFilter,
        yearStandardIds, learnerStandardIds, learner, visibility);
    List<Map<String, Object>> data = matchingSkills.stream().map(this::toSkillResponse).toList();
    return ApiResponseDto.success(data);
  }

  /** Applies the requested filters and caller visibility rules before building skill responses. */
  private List<Skill> matchingSkills(
      Integer organizationId,
      String search,
      String type,
      String level,
      Integer standardId,
      Integer subjectId,
      Boolean activeFilter,
      List<Integer> yearStandardIds,
      List<Integer> learnerStandardIds,
      boolean learner,
      SkillVisibility visibility) {
    return skills.findAllByOrganizationIdAndDeletedAtIsNull(organizationId).stream()
        .filter(skill -> search == null
            || skill.getName().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
        .filter(skill -> type == null || type.equals(skill.getType().name()))
        .filter(skill -> level == null || level.equals(skill.getLevel().name()))
        .filter(skill -> standardId == null || Objects.equals(standardId, skill.getStandardId()))
        .filter(skill -> subjectId == null || Objects.equals(subjectId, skill.getSubjectId()))
        .filter(skill -> activeFilter == null || activeFilter == skill.isActive())
        .filter(skill -> yearStandardIds.isEmpty() || skill.getStandardId() == null
            || yearStandardIds.contains(skill.getStandardId()))
        .filter(skill -> !learner || (!learnerStandardIds.isEmpty()
            && skill.isActive()
            && skill.isPublished()
            && (skill.getStandardId() == null || learnerStandardIds.contains(skill.getStandardId()))))
        .filter(skill -> learner || visibility.allows(skill))
        .sorted(Comparator.comparing(Skill::getLevel)
            .thenComparing(Skill::getName, String.CASE_INSENSITIVE_ORDER))
        .toList();
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(toSkillResponse(requireSkill(id)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, SkillRequestDto body) {
    Integer organizationId = current.organizationId();
    Skill skill = requireSkill(id);
    SkillLevel level = body.getLevel() == null ? skill.getLevel() : body.getLevel();
    SkillType type = body.getType() == null ? skill.getType() : body.getType();
    validateTypeAndLevel(type, level);
    Integer standardId =
        body.getStandardId() != null ? body.getStandardId() : skill.getStandardId();
    Integer subjectId =
        body.getSubjectId() != null ? body.getSubjectId() : skill.getSubjectId();
    validateScope(organizationId, level.name(), standardId, subjectId);

    if (body.getName() != null)
      skill.setName(body.getName());
    skill.setType(type);
    skill.setLevel(level);
    skill.setStandardId(level == SkillLevel.School ? null : standardId);
    skill.setSubjectId(level == SkillLevel.Subject ? subjectId : null);
    if (body.getDescription() != null) skill.setDescription(textOrNull(body.getDescription()));
    if (body.getOptions() != null) skill.setOptions(options(body.getOptions()));
    if (body.getActive() != null) skill.setActive(body.getActive());
    if (body.getPublished() != null) skill.setPublished(body.getPublished());
    assertWriteScope("EDIT_SKILL", level.name(), skill.getStandardId(), skill.getSubjectId());
    skill.setUpdatedAt(Instant.now());
    ensureUnique(skill, id);
    return ApiResponseDto.success("Skill updated successfully", toSkillResponse(skills.save(skill)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Skill skill = requireSkill(id);
    assertWriteScope("DELETE_SKILL", skill.getLevel().name(), skill.getStandardId(), skill.getSubjectId());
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
    List<?> permissions = jwtPermissions();
    if (permissions == null) {
      throw new org.springframework.security.access.AccessDeniedException(
          "A validated JWT is required");
    }
    String direct = action.toUpperCase(Locale.ROOT);
    if (permissions.stream().anyMatch(value -> direct.equals(permissionName(value)))) return;
    SkillPermissionScopes scopes = permissionScopes(permissions, direct);
    if ("School".equals(level) || standardId == null || (!scopes.classScope() && !scopes.subjectScope())) {
      throw new org.springframework.security.access.AccessDeniedException(
          "Not authorized to manage a skill at this level");
    }
    boolean assigned = hasWriteAssignment(standardId, subjectId, scopes);
    if (!assigned)
      throw new org.springframework.security.access.AccessDeniedException(
          "Not authorized for this class or subject");
  }

  /** Returns permissions from the authenticated JWT, or null when the request has no JWT auth. */
  private List<?> jwtPermissions() {
    var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext()
        .getAuthentication();
    if (!(authentication instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken jwt)) {
      return null;
    }
    Object rawPermissions = jwt.getToken().getClaims().get("permissions");
    return rawPermissions instanceof List<?> list ? list : List.of();
  }

  /** Resolves class and subject scope grants for the requested skill permission. */
  private SkillPermissionScopes permissionScopes(List<?> permissions, String action) {
    boolean classScope = permissions.stream().anyMatch(value -> List.of(
        action + "_CLASS_SCOPE", action + "_STANDARD_LEVEL", action + "_CLASS_LEVEL")
        .contains(permissionName(value)));
    boolean subjectScope = permissions.stream().anyMatch(value -> List.of(
        action + "_SUBJECT_SCOPE", action + "_SUBJECT_LEVEL").contains(permissionName(value)));
    return new SkillPermissionScopes(classScope, subjectScope);
  }

  /** Checks the caller's class or subject assignment against the current academic year. */
  private boolean hasWriteAssignment(
      Integer standardId, Integer subjectId, SkillPermissionScopes scopes) {
    Integer yearId = current.academicYearId();
    return teacherAssignments.findForUser(current.userId(), current.organizationId()).stream()
        .filter(assignment -> assignment.getStandard() != null
            && standardId.equals(assignment.getStandard().getId()))
        .filter(assignment -> yearId == null || assignment.getAcademicYear() == null
            || yearId.equals(assignment.getAcademicYear().getId()))
        .anyMatch(assignment -> scopes.classScope()
            || "SUBJECT_TEACHER".equals(assignment.getType())
                && (subjectId == null || assignment.getSubject() != null
                    && subjectId.equals(assignment.getSubject().getId())));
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
    List<?> permissions = jwtPermissions();
    if (permissions == null) {
      return SkillVisibility.schoolOnlyAccess();
    }
    if (permissions.stream().anyMatch(value -> "VIEW_SKILL".equals(permissionName(value)))) {
      return SkillVisibility.allAccess();
    }
    SkillPermissionScopes scopes = permissionScopes(permissions, "VIEW_SKILL");
    if (!scopes.classScope() && !scopes.subjectScope()) return SkillVisibility.schoolOnlyAccess();
    return assignmentVisibility(organizationId, academicYearId, scopes);
  }

  /** Builds the allowed class and subject ID sets from the caller's teacher assignments. */
  private SkillVisibility assignmentVisibility(
      Integer organizationId, Integer academicYearId, SkillPermissionScopes scopes) {
    List<com.ellifo.backend.entity.TeacherStandardSubject> assignments =
        teacherAssignments.findForUser(current.userId(), organizationId).stream()
            .filter(assignment -> academicYearId == null || assignment.getAcademicYear() == null
                || academicYearId.equals(assignment.getAcademicYear().getId()))
            .filter(assignment -> !scopes.subjectScope()
                || "SUBJECT_TEACHER".equals(assignment.getType()))
            .toList();
    List<Integer> standardIds = assignments.stream()
        .filter(assignment -> assignment.getStandard() != null)
        .map(assignment -> assignment.getStandard().getId()).distinct().toList();
    List<Integer> subjectIds = assignments.stream()
        .filter(assignment -> assignment.getSubject() != null)
        .map(assignment -> assignment.getSubject().getId()).distinct().toList();
    return new SkillVisibility(false, false, standardIds,
        scopes.subjectScope() ? subjectIds : null);
  }

  private record SkillPermissionScopes(boolean classScope, boolean subjectScope) {}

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

  private void validateTypeAndLevel(SkillType type, SkillLevel level) {
    if (type == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid skill type");
    if (level == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid skill level");
  }

  private void ensureUnique(Skill skill, Integer excludeId) {
    boolean duplicate =
        skills.findAllByOrganizationIdAndDeletedAtIsNull(skill.getOrganizationId()).stream()
            .anyMatch(
                existing ->
                    !Objects.equals(existing.getId(), excludeId)
                        && existing.getName().equalsIgnoreCase(skill.getName())
                        && existing.getLevel() == skill.getLevel()
                        && Objects.equals(existing.getStandardId(), skill.getStandardId())
                        && Objects.equals(existing.getSubjectId(), skill.getSubjectId()));
    if (duplicate)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Skill name already exists");
  }

  private Map<String, Object> toSkillResponse(Skill skill) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", skill.getId());
    row.put("organization_id", skill.getOrganizationId());
    row.put("name", skill.getName());
    row.put("type", skill.getType().name());
    row.put("level", skill.getLevel().name());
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

  private List<Map<String, Object>> options(List<SkillOptionRequestDto> value) {
    if (value == null) return null;
    List<Map<String, Object>> normalized = new ArrayList<>();
    for (SkillOptionRequestDto option : value) {
      if (option.getKey() == null || option.getLabel() == null || option.getLabel().isBlank()) continue;
      normalized.add(Map.of("key", option.getKey(), "label", option.getLabel().trim()));
    }
    return normalized;
  }

  private boolean bool(Object value, boolean fallback) {
    return value == null
        ? fallback
        : value instanceof Boolean bool ? bool : Boolean.parseBoolean(value.toString());
  }

  private Integer parseInteger(Object value) {
    if (value == null || value.toString().isBlank()) return null;
    try {
      return Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid numeric filter");
    }
  }


  private String textOrNull(Object value) {
    return value == null || value.toString().isBlank() ? null : value.toString().trim();
  }
}
