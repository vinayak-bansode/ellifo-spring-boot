package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.MigrationHistory;
import com.ellifo.backend.entity.PromotionRule;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.repository.MigrationHistoryRepository;
import com.ellifo.backend.repository.PromotionRuleRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class MigrationService {
  private final CurrentUserService currentUserService;
  private final AcademicYearService academicYearService;
  private final StandardRepository standardRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final StudentRepository studentRepository;
  private final SubjectRepository subjectRepository;
  private final TeacherStandardSubjectRepository teacherAssignmentRepository;
  private final MigrationHistoryRepository migrationHistoryRepository;
  private final PromotionRuleRepository promotionRuleRepository;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> history(String type, String status) {
    List<MigrationHistory> histories =
        migrationHistoryRepository.findAllByOrganizationIdOrderByCreatedAtDesc(
            currentUserService.organizationId());
    List<Map<String, Object>> rows =
        histories.stream()
            .filter(h -> type == null || type.isBlank() || type.equals(h.getType()))
            .filter(h -> status == null || status.isBlank() || status.equals(h.getStatus()))
            .map(this::historyMap)
            .toList();
    return ApiResponseDto.success("Migration history retrieved successfully", rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> status(Integer id) {
    return ApiResponseDto.success("Migration status retrieved successfully", history(id));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> report(Integer id) {
    Map<String, Object> row = history(id);
    return ApiResponseDto.success(
        "Migration report retrieved successfully",
        row.get("report") instanceof Map<?, ?> report
            ? castMap(report)
            : Map.of("report", row.get("report")));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> promotionRules(Integer yearId) {
    Integer org = currentUserService.organizationId();
    List<PromotionRule> rules = promotionRuleRepository.findAllByOrganizationId(org);
    List<Integer> standardIds = rules.stream().map(PromotionRule::getStandardId).distinct().toList();
    Map<Integer, Standard> standards = standardRepository
        .findAllByOrganization_IdAndIdIn(org, standardIds)
        .stream()
        .collect(java.util.stream.Collectors.toMap(Standard::getId, standard -> standard));
    List<Map<String, Object>> rows =
        rules.stream()
            .filter(
                rule -> {
                  Standard standard = standards.get(rule.getStandardId());
                  return standard != null
                      && (yearId == null
                          || (standard.getAcademicYear() != null
                              && yearId.equals(standard.getAcademicYear().getId())));
                })
            .map(this::promotionRuleMap)
            .toList();
    return ApiResponseDto.success("Promotion rules retrieved successfully", rows);
  }

  @Transactional
  public ApiResponseDto<List<Map<String, Object>>> updatePromotionRules(
      List<com.ellifo.backend.dto.MigrationRequestDto.PromotionRuleRequestDto> rules) {
    Integer org = currentUserService.organizationId();
    Set<Integer> requestedStandardIds = rules.stream()
        .flatMap(rule -> java.util.stream.Stream.of(rule.getStandardId(), rule.getNextStandardId()))
        .filter(Objects::nonNull)
        .collect(java.util.stream.Collectors.toSet());
    Map<Integer, Standard> standards = standardRepository
        .findAllByOrganization_IdAndIdIn(org, List.copyOf(requestedStandardIds))
        .stream()
        .collect(java.util.stream.Collectors.toMap(Standard::getId, standard -> standard));
    for (var rule : rules) {
      if (!standards.containsKey(rule.getStandardId()))
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found");
      if (rule.getNextStandardId() != null && !standards.containsKey(rule.getNextStandardId()))
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Next standard not found");
    }
    Set<Integer> years = rules.stream()
        .map(rule -> standards.get(rule.getStandardId()).getAcademicYear())
        .filter(Objects::nonNull)
        .map(year -> year.getId())
        .collect(java.util.stream.Collectors.toSet());
    if (!years.isEmpty()) {
      List<Integer> standardIds = standardRepository.findAllByOrganization_IdAndAcademicYear_IdIn(
              org, years)
          .stream()
          .filter(standard -> standard.getAcademicYear() != null
              && years.contains(standard.getAcademicYear().getId()))
          .map(Standard::getId)
          .toList();
      if (!standardIds.isEmpty())
        promotionRuleRepository.deleteAllByOrganizationIdAndStandardIdIn(org, standardIds);
    }
    Instant updatedAt = Instant.now();
    List<PromotionRule> replacements = new ArrayList<>();
    for (var rule : rules) {
      PromotionRule promotionRule = new PromotionRule();
      promotionRule.setOrganizationId(org);
      promotionRule.setStandardId(rule.getStandardId());
      promotionRule.setNextStandardId(rule.getNextStandardId());
      promotionRule.setCreatedAt(updatedAt);
      promotionRule.setUpdatedAt(updatedAt);
      replacements.add(promotionRule);
    }
    promotionRuleRepository.saveAll(replacements);
    return promotionRules(null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> studentPreview(com.ellifo.backend.dto.MigrationRequestDto request) {
    Params p = params(request);
    validateYears(p);
    List<Integer> ids = intList(request.getStudentIds());
    Standard target =
        resolveTarget(p.organizationId(), p.targetStandardId(), p.targetYearId(), false);
    List<StudentStandard> source =
        studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            p.sourceStandardId(), p.organizationId(), p.sourceYearId());
    Set<Integer> selected = new HashSet<>(ids);
    Set<Integer> existing =
        studentStandardRepository
            .findAllByOrganization_IdAndAcademicYear_Id(p.organizationId(), p.targetYearId())
            .stream()
            .map(mapping -> mapping.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    List<Map<String, Object>> promotions = new ArrayList<>(), skipped = new ArrayList<>();
    Set<Integer> sourceIds = new HashSet<>();
    for (StudentStandard mapping : source) {
      Integer studentId = mapping.getStudent().getId();
      sourceIds.add(studentId);
      if (!selected.contains(studentId)) continue;
      appendStudentPreviewRow(mapping, existing, target, p, promotions, skipped);
    }
    appendStudentsOutsideSource(ids, sourceIds, skipped);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("source_academic_year_id", p.sourceYearId());
    data.put("target_academic_year_id", p.targetYearId());
    data.put("source_standard_id", p.sourceStandardId());
    data.put("target_standard_id", target == null ? null : target.getId());
    data.put("promotions", promotions);
    data.put("skipped", skipped);
    data.put("total_students", source.size());
    data.put("eligible_for_migration", promotions.size());
    return ApiResponseDto.success("Student migration preview completed", data);
  }

  /** Builds either a promotable student row or the reason it cannot be migrated. */
  private void appendStudentPreviewRow(
      StudentStandard mapping,
      Set<Integer> existing,
      Standard target,
      Params params,
      List<Map<String, Object>> promotions,
      List<Map<String, Object>> skipped) {
    Integer studentId = mapping.getStudent().getId();
    if (existing.contains(studentId)) {
      skipped.add(Map.of(
          "student_id", studentId, "reason", "Student already has mapping in target year"));
      return;
    }
    promotions.add(Map.of(
        "student_id", studentId,
        "student_name", mapping.getStudent().getFirstName() + " " + mapping.getStudent().getLastName(),
        "roll_number", mapping.getStudent().getRollNumber() == null
            ? "" : mapping.getStudent().getRollNumber(),
        "current_standard_id", params.sourceStandardId(),
        "target_standard_id", target == null ? 0 : target.getId(),
        "target_class_pending", target == null));
  }

  private void appendStudentsOutsideSource(
      List<Integer> requestedIds, Set<Integer> sourceIds, List<Map<String, Object>> skipped) {
    for (Integer studentId : requestedIds) {
      if (!sourceIds.contains(studentId)) {
        skipped.add(Map.of(
            "student_id", studentId, "reason", "Not in the source class for that year"));
      }
    }
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeStudents(com.ellifo.backend.dto.MigrationRequestDto request) {
    Params p = params(request);
    validateYears(p);
    List<Integer> ids = intList(request.getStudentIds());
    Standard target =
        resolveTarget(p.organizationId(), p.targetStandardId(), p.targetYearId(), true);
    Integer migrationId = insertHistory("student-mappings", request);
    Set<Integer> sourceIds = studentStandardRepository
        .findAllByOrganization_IdAndAcademicYear_IdAndStandard_Id(
            p.organizationId(), p.sourceYearId(), p.sourceStandardId())
        .stream()
        .map(mapping -> mapping.getStudent().getId())
        .collect(java.util.stream.Collectors.toSet());
    Set<Integer> existingTargetIds = studentStandardRepository
        .findAllByOrganization_IdAndAcademicYear_Id(p.organizationId(), p.targetYearId())
        .stream()
        .map(mapping -> mapping.getStudent().getId())
        .collect(java.util.stream.Collectors.toSet());
    var targetYear = academicYearService.findInOrganization(p.targetYearId(), p.organizationId())
        .orElseThrow();
    List<Map<String, Object>> failed = new ArrayList<>();
    List<StudentStandard> mappingsToCreate = studentMappingsToCreate(
        ids, sourceIds, existingTargetIds, target, targetYear, p, failed);
    List<Integer> created = studentStandardRepository.saveAll(mappingsToCreate).stream()
        .map(StudentStandard::getId).toList();
    Map<String, Object> report = studentMigrationReport(ids.size(), created, failed, p, target.getId());
    finishHistory(migrationId, "COMPLETED", report, null);
    return ApiResponseDto.success("Student mappings migrated successfully", report);
  }

  /** Builds valid target-year mappings and records why selected IDs could not be moved. */
  private List<StudentStandard> studentMappingsToCreate(
      List<Integer> studentIds,
      Set<Integer> sourceIds,
      Set<Integer> existingTargetIds,
      Standard target,
      com.ellifo.backend.entity.AcademicYear targetYear,
      Params params,
      List<Map<String, Object>> failed) {
    List<StudentStandard> mappings = new ArrayList<>();
    for (Integer studentId : studentIds) {
      if (!sourceIds.contains(studentId)) {
        failed.add(
            Map.of("student_id", studentId, "reason", "Not in the source class for that year"));
        continue;
      }
      if (!existingTargetIds.add(studentId)) {
        failed.add(
            Map.of(
                "student_id",
                studentId,
                "reason",
                "Student already has mapping in target academic year"));
        continue;
      }
      StudentStandard mapping = new StudentStandard();
      mapping.setStudent(jdbcStudent(studentId, params.organizationId()));
      mapping.setStandard(target);
      mapping.setAcademicYear(targetYear);
      mapping.setOrganization(target.getOrganization());
      mapping.setCreatedAt(Instant.now());
      mapping.setUpdatedAt(Instant.now());
      mappings.add(mapping);
    }
    return mappings;
  }

  /** Builds the student mapping report with the selected year and class identifiers. */
  private Map<String, Object> studentMigrationReport(
      int totalStudents,
      List<Integer> createdIds,
      List<Map<String, Object>> failed,
      Params params,
      Integer targetStandardId) {
    Map<String, Object> report = new LinkedHashMap<>();
    report.put(
        "summary",
        Map.of(
            "total_students",
            totalStudents,
            "successful",
            createdIds.size(),
            "failed",
            failed.size(),
            "source_academic_year_id",
            params.sourceYearId(),
            "target_academic_year_id",
            params.targetYearId(),
            "source_standard_id",
            params.sourceStandardId(),
            "target_standard_id",
            targetStandardId));
    report.put("mappings_created", createdIds.size());
    report.put("created_mapping_ids", createdIds);
    report.put("failed_students", failed);
    report.put("created_standard_ids", List.of());
    return report;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> standardsPreview(com.ellifo.backend.dto.MigrationRequestDto request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = request.getSourceAcademicYearId(),
        targetYear = request.getTargetAcademicYearId();
    academicYearService
        .findInOrganization(sourceYear, org)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Source academic year not found"));
    academicYearService
        .findInOrganization(targetYear, org)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Target academic year not found"));
    var source = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
    var target = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    Set<String> keys = new HashSet<>();
    target.forEach(s -> keys.add(classKey(s)));
    List<String> toCreate =
        source.stream()
            .filter(s -> !keys.contains(classKey(s)))
            .map(s -> s.getClassName() + (s.getSection() == null ? "" : " " + s.getSection()))
            .toList();
    return ApiResponseDto.success(
        "Standards migration preview completed",
        Map.of(
            "source_academic_year_id",
            sourceYear,
            "target_academic_year_id",
            targetYear,
            "source_count",
            source.size(),
            "target_count",
            target.size(),
            "classes_to_create",
            toCreate,
            "summary",
            Map.of("created", toCreate.size(), "existing", source.size() - toCreate.size())));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeStandards(com.ellifo.backend.dto.MigrationRequestDto request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = request.getSourceAcademicYearId(),
        targetYear = request.getTargetAcademicYearId();
    academicYearService
        .findInOrganization(sourceYear, org)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Source academic year not found"));
    academicYearService
        .findInOrganization(targetYear, org)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Target academic year not found"));
    Integer historyId = insertHistory("standards", request);
    var source = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
    var target = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    var targetAcademicYear = academicYearService.findInOrganization(targetYear, org).orElseThrow();
    Set<String> keys = new HashSet<>();
    target.forEach(s -> keys.add(classKey(s)));
    List<Standard> copies = new ArrayList<>();
    for (Standard sourceStandard : source) {
      if (!keys.add(classKey(sourceStandard))) continue;
      copies.add(copyStandardEntity(sourceStandard, targetAcademicYear));
    }
    List<Integer> created = standardRepository.saveAll(copies).stream().map(Standard::getId).toList();
    Map<String, Object> report =
        Map.of(
            "summary",
            Map.of("created", created.size(), "existing", source.size() - created.size()),
            "created_standard_ids",
            created);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Standards migrated successfully", report);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> academicPreview(com.ellifo.backend.dto.MigrationRequestDto request) {
    Map<String, Object> standardData = standardsPreview(request).data();
    int org = currentUserService.organizationId();
    Integer sourceYear = request.getSourceAcademicYearId(),
        targetYear = request.getTargetAcademicYearId();
    List<Standard> targets =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    Map<String, Standard> targetByKey = new HashMap<>();
    targets.forEach(s -> targetByKey.put(classKey(s), s));
    long subjectCount =
        subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear).size();
    long teacherCount =
        teacherAssignmentRepository.findAllByOrganization_Id(org).stream()
            .filter(
                a -> a.getAcademicYear() != null && sourceYear.equals(a.getAcademicYear().getId()))
            .count();
    Map<String, Object> result = new LinkedHashMap<>();
    result.put(
        "standards",
        Map.of(
            "to_create",
            standardData.get("summary") instanceof Map<?, ?> m ? m.get("created") : 0,
            "existing",
            standardData.get("summary") instanceof Map<?, ?> m ? m.get("existing") : 0));
    result.put("subjects", Map.of("to_create", subjectCount));
    result.put("skills", Map.of("in_source_year", 0));
    result.put("teacher_assignments", Map.of("in_source_year", teacherCount));
    return ApiResponseDto.success("Academic migration preview completed", result);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeAcademic(com.ellifo.backend.dto.MigrationRequestDto request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = request.getSourceAcademicYearId(),
        targetYear = request.getTargetAcademicYearId();
    var include = request.getInclude();
    Integer historyId = insertHistory("academic", request);
    List<Standard> sourceStandards =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
    List<Standard> targetStandards =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    AcademicStandardCopies standards = copyMissingAcademicStandards(
        sourceStandards, targetStandards, targetYear, org);
    SubjectMigrationCopies subjects = shouldIncludeSubjects(include)
        ? copyAcademicSubjects(org, sourceYear, targetYear, standards.targetByKey())
        : new SubjectMigrationCopies(Map.of(), List.of());
    List<Integer> createdAssignmentIds = shouldIncludeAssignments(include)
        ? copyAcademicTeacherAssignments(
            org, sourceYear, targetYear, standards.targetByKey(), subjects.subjectIds())
        : List.of();
    Map<String, Object> report = academicMigrationReport(sourceStandards.size(), standards, subjects, createdAssignmentIds);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Academic migration completed", report);
  }

  private Map<String, Object> academicMigrationReport(
      int sourceStandardCount,
      AcademicStandardCopies standards,
      SubjectMigrationCopies subjects,
      List<Integer> assignmentIds) {
    List<Integer> standardIds = standards.createdIds();
    List<Integer> subjectIds = subjects.createdIds();
    return Map.of(
        "standards", Map.of("summary", Map.of("created", standardIds.size(), "existing", sourceStandardCount - standardIds.size()), "created_standard_ids", standardIds),
        "subjects", Map.of("summary", Map.of("created", subjectIds.size(), "existing", 0), "created_subject_ids", subjectIds),
        "skills", Map.of("summary", Map.of("created", 0, "in_source_year", 0), "created_skill_ids", List.of()),
        "teacher_assignments", Map.of("summary", Map.of("copied", assignmentIds.size()), "created_assignment_ids", assignmentIds));
  }

  /** Copies missing standards first so later subject and assignment copies can target them. */
  private AcademicStandardCopies copyMissingAcademicStandards(
      List<Standard> sourceStandards, List<Standard> targetStandards, Integer targetYear, Integer org) {
    Map<String, Standard> targetByKey = new HashMap<>();
    targetStandards.forEach(standard -> targetByKey.put(classKey(standard), standard));
    var academicYear = academicYearService.findInOrganization(targetYear, org).orElseThrow();
    List<Standard> createdStandards = new ArrayList<>();
    for (Standard source : sourceStandards) {
      if (targetByKey.containsKey(classKey(source))) continue;
      Standard copy = copyStandardEntity(source, academicYear);
      createdStandards.add(copy);
      targetByKey.put(classKey(copy), copy);
    }
    standardRepository.saveAll(createdStandards);
    return new AcademicStandardCopies(
        targetByKey, createdStandards.stream().map(Standard::getId).toList());
  }

  /** Copies source-year subjects in one batch and returns source-to-target subject IDs. */
  private SubjectMigrationCopies copyAcademicSubjects(
      Integer org, Integer sourceYear, Integer targetYear, Map<String, Standard> targetStandards) {
    List<Subject> sources = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
    List<Subject> targets = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    Map<String, Subject> targetByKey = new HashMap<>();
    for (Subject target : targets) targetByKey.put(subjectMigrationKey(target), target);
    var targetAcademicYear = academicYearService.findInOrganization(targetYear, org).orElseThrow();
    Map<Integer, Integer> subjectIds = new HashMap<>();
    List<Subject> created = new ArrayList<>();
    Map<Integer, Subject> createdBySourceId = new HashMap<>();
    for (Subject source : sources) {
      Standard targetStandard = source.getStandard() == null
          ? null
          : targetStandards.get(classKey(source.getStandard()));
      Subject matchingTarget = targetByKey.get(subjectMigrationKey(source, targetStandard));
      if (matchingTarget != null) {
        subjectIds.put(source.getId(), matchingTarget.getId());
        continue;
      }
      Subject copy = new Subject();
      copy.setOrganization(source.getOrganization());
      copy.setAcademicYear(targetAcademicYear);
      copy.setStandard(targetStandard);
      copy.setName(source.getName());
      copy.setCode(source.getCode());
      copy.setDescription(source.getDescription());
      copy.setActive(source.isActive());
      copy.setElective(source.isElective());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      created.add(copy);
      createdBySourceId.put(source.getId(), copy);
      targetByKey.put(subjectMigrationKey(copy), copy);
    }
    subjectRepository.saveAll(created);
    createdBySourceId.forEach((sourceId, createdSubject) -> subjectIds.put(sourceId, createdSubject.getId()));
    return new SubjectMigrationCopies(subjectIds, created.stream().map(Subject::getId).toList());
  }

  /** Copies missing teacher assignments using preloaded source and target assignment sets. */
  private List<Integer> copyAcademicTeacherAssignments(
      Integer org,
      Integer sourceYear,
      Integer targetYear,
      Map<String, Standard> targetStandards,
      Map<Integer, Integer> subjectIds) {
    var assignments = teacherAssignmentRepository.findAllByOrganization_Id(org);
    List<TeacherStandardSubject> sources = assignments.stream()
        .filter(assignment -> assignment.getAcademicYear() != null
            && sourceYear.equals(assignment.getAcademicYear().getId()))
        .toList();
    List<TeacherStandardSubject> targets = assignments.stream()
        .filter(assignment -> assignment.getAcademicYear() != null
            && targetYear.equals(assignment.getAcademicYear().getId()))
        .toList();
    var targetAcademicYear = academicYearService.findInOrganization(targetYear, org).orElseThrow();
    Map<Integer, Subject> targetSubjects = subjectRepository
        .findAllByOrganization_IdAndAcademicYear_Id(org, targetYear).stream()
        .collect(java.util.stream.Collectors.toMap(Subject::getId, subject -> subject));
    Set<String> targetAssignmentKeys = targets.stream()
        .map(this::teacherAssignmentMigrationKey)
        .collect(java.util.stream.Collectors.toSet());
    List<TeacherStandardSubject> created = new ArrayList<>();
    for (TeacherStandardSubject source : sources) {
      Standard targetStandard = source.getStandard() == null
          ? null
          : targetStandards.get(classKey(source.getStandard()));
      Integer targetSubjectId = source.getSubject() == null ? null : subjectIds.get(source.getSubject().getId());
      String assignmentKey = teacherAssignmentMigrationKey(
          source.getUser().getId(),
          targetStandard == null ? null : targetStandard.getId(),
          targetSubjectId);
      if (!targetAssignmentKeys.add(assignmentKey)) continue;
      TeacherStandardSubject copy = new TeacherStandardSubject();
      copy.setOrganization(source.getOrganization());
      copy.setUser(source.getUser());
      copy.setAcademicYear(targetAcademicYear);
      copy.setStandard(targetStandard);
      copy.setSubject(targetSubjects.get(targetSubjectId));
      copy.setType(source.getType());
      copy.setClassTeacher(source.isClassTeacher());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      created.add(copy);
    }
    teacherAssignmentRepository.saveAll(created);
    return created.stream().map(TeacherStandardSubject::getId).toList();
  }

  private String teacherAssignmentMigrationKey(TeacherStandardSubject assignment) {
    return teacherAssignmentMigrationKey(
        assignment.getUser().getId(),
        assignment.getStandard() == null ? null : assignment.getStandard().getId(),
        assignment.getSubject() == null ? null : assignment.getSubject().getId());
  }

  private String teacherAssignmentMigrationKey(Integer userId, Integer standardId, Integer subjectId) {
    return userId + "|" + standardId + "|" + subjectId;
  }

  private String subjectMigrationKey(Subject subject) {
    return subjectMigrationKey(subject, subject.getStandard());
  }

  private String subjectMigrationKey(Subject subject, Standard targetStandard) {
    String nameOrCode = subject.getCode() != null && !subject.getCode().isBlank()
        ? subject.getCode().toLowerCase(Locale.ROOT)
        : subject.getName().toLowerCase(Locale.ROOT);
    return (targetStandard == null ? "" : targetStandard.getId()) + "|" + nameOrCode;
  }

  /** Keeps the explicit subject migration's existing name-and-code duplicate rule. */
  private String subjectCopyKey(Subject subject, Standard standard) {
    return (standard == null ? "" : standard.getId()) + "|"
        + Objects.toString(subject.getCode(), "") + "|"
        + Objects.toString(subject.getName(), "");
  }

  private boolean shouldIncludeSubjects(
      com.ellifo.backend.dto.MigrationRequestDto.MigrationIncludeDto include) {
    return include == null || !Boolean.FALSE.equals(include.getSubjects());
  }

  private boolean shouldIncludeAssignments(
      com.ellifo.backend.dto.MigrationRequestDto.MigrationIncludeDto include) {
    return include == null || !Boolean.FALSE.equals(include.getTeacherAssignments());
  }

  private record AcademicStandardCopies(Map<String, Standard> targetByKey, List<Integer> createdIds) {}

  private record SubjectMigrationCopies(Map<Integer, Integer> subjectIds, List<Integer> createdIds) {}

  @Transactional
  public ApiResponseDto<Map<String, Object>> rollback(Integer id) {
    Map<String, Object> row = history(id);
    if (!"COMPLETED".equals(row.get("status")))
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only completed migrations can be rolled back");
    Map<String, Object> report = row.get("report") instanceof Map<?, ?> m ? castMap(m) : Map.of();
    if ("student-mappings".equals(row.get("type"))) {
      List<Integer> ids = intList(report.get("created_mapping_ids"));
      if (!ids.isEmpty()) {
        List<StudentStandard> mappings = studentStandardRepository.findAllByOrganization_IdAndIdIn(
            currentUserService.organizationId(), ids);
        studentStandardRepository.deleteAll(mappings);
      }
    } else if ("standards".equals(row.get("type"))) {
      List<Integer> ids = intList(report.get("created_standard_ids"));
      if (!ids.isEmpty()) {
        List<StudentStandard> mappings = studentStandardRepository
            .findAllByOrganization_IdAndStandard_IdIn(currentUserService.organizationId(), ids);
        Set<Integer> referencedStandardIds = mappings.stream()
            .map(mapping -> mapping.getStandard().getId())
            .collect(java.util.stream.Collectors.toSet());
        List<Standard> deletableStandards = standardRepository
            .findAllByOrganization_IdAndIdIn(currentUserService.organizationId(), ids).stream()
            .filter(standard -> !referencedStandardIds.contains(standard.getId()))
            .toList();
        standardRepository.deleteAll(deletableStandards);
      }
    } else
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "This migration has no rollback plan recorded");
    finishHistory(id, "ROLLED_BACK", report, null);
    return ApiResponseDto.success(
        "Migration rolled back successfully", Map.of("rolled_back", true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> studentYearPreview(com.ellifo.backend.dto.MigrationRequestDto request) {
    YearPair pair = yearPair(request);
    Set<Integer> retain = new HashSet<>(intList(request.getRetainStudentIds())),
        exclude = new HashSet<>(intList(request.getExcludeStudentIds()));
    Map<Integer, Integer> standards =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), false);
    Map<Integer, Integer> promotions = new HashMap<>();
    promotionRuleRepository
        .findAllByOrganizationId(pair.organizationId())
        .forEach(rule -> promotions.put(rule.getStandardId(), rule.getNextStandardId()));
    Set<Integer> already =
        studentStandardRepository
            .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.targetYear())
            .stream()
            .map(m -> m.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    List<Map<String, Object>> planned = new ArrayList<>(),
        graduated = new ArrayList<>(),
        skipped = new ArrayList<>(),
        duplicates = new ArrayList<>();
    for (StudentStandard mapping :
        studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(
            pair.organizationId(), pair.sourceYear())) {
      appendStudentYearPreviewRow(
          mapping, retain, exclude, promotions, already, standards, planned, graduated, skipped, duplicates);
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("source_academic_year_id", pair.sourceYear());
    out.put("target_academic_year_id", pair.targetYear());
    out.put("promotions", planned);
    out.put("graduations", graduated);
    out.put("skipped", skipped);
    out.put("duplicates", duplicates);
    out.put("count", planned.size());
    return ApiResponseDto.success("Student migration preview completed", out);
  }

  /** Categorizes a student's year transition as excluded, graduated, duplicate, or planned. */
  private void appendStudentYearPreviewRow(
      StudentStandard mapping,
      Set<Integer> retainedStudentIds,
      Set<Integer> excludedStudentIds,
      Map<Integer, Integer> promotionRules,
      Set<Integer> existingTargetStudentIds,
      Map<Integer, Integer> targetStandardIds,
      List<Map<String, Object>> planned,
      List<Map<String, Object>> graduated,
      List<Map<String, Object>> skipped,
      List<Map<String, Object>> duplicates) {
    Integer studentId = mapping.getStudent().getId();
    Integer currentStandardId = mapping.getStandard().getId();
    if (excludedStudentIds.contains(studentId)) {
      skipped.add(Map.of("student_id", studentId, "reason", "excluded"));
      return;
    }
    Integer nextSourceStandardId = retainedStudentIds.contains(studentId)
        ? currentStandardId
        : promotionRules.get(currentStandardId);
    if (nextSourceStandardId == null) {
      graduated.add(Map.of(
          "student_id", studentId, "current_standard_id", currentStandardId));
      return;
    }
    if (existingTargetStudentIds.contains(studentId)) {
      duplicates.add(Map.of(
          "student_id", studentId, "reason", "Student already has a class in the target year"));
      return;
    }
    Integer targetStandardId = targetStandardIds.get(nextSourceStandardId);
    planned.add(Map.of(
        "student_id", studentId,
        "current_standard_id", currentStandardId,
        "source_next_standard_id", nextSourceStandardId,
        "next_standard_id", targetStandardId == null ? 0 : targetStandardId,
        "target_class_pending", targetStandardId == null,
        "student_status", mapping.getStudent().getStatus() == null
            ? "" : mapping.getStudent().getStatus()));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeStudentYearMappings(
      com.ellifo.backend.dto.MigrationRequestDto request) {
    YearPair pair = yearPair(request);
    Map<Integer, Integer> standardMap =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), true);
    Integer historyId = insertHistory("student-mappings", request);
    var targetYear = academicYearService.findInOrganization(pair.targetYear(), pair.organizationId())
        .orElseThrow();
    Map<Integer, Standard> targetStandards = standardRepository
        .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.targetYear())
        .stream()
        .collect(java.util.stream.Collectors.toMap(Standard::getId, standard -> standard));
    List<StudentStandard> sourceMappings = studentStandardRepository
        .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.sourceYear());
    StudentYearMappingPlan plan = planStudentYearMappings(request, pair, standardMap, targetYear, targetStandards, sourceMappings);
    List<Integer> created = studentStandardRepository.saveAll(plan.mappingsToCreate()).stream()
        .map(StudentStandard::getId).toList();
    Map<String, Object> report = studentYearMappingReport(created, plan.skipped());
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Student mappings migrated successfully", report);
  }

  /** Plans target enrollments in memory after the source and target data has been loaded. */
  private StudentYearMappingPlan planStudentYearMappings(
      com.ellifo.backend.dto.MigrationRequestDto request,
      YearPair pair,
      Map<Integer, Integer> standardMap,
      com.ellifo.backend.entity.AcademicYear targetYear,
      Map<Integer, Standard> targetStandards,
      List<StudentStandard> sourceMappings) {
    Map<Integer, Integer> ruleMap = new HashMap<>();
    promotionRuleRepository
        .findAllByOrganizationId(pair.organizationId())
        .forEach(rule -> ruleMap.put(rule.getStandardId(), rule.getNextStandardId()));
    Set<Integer> retainIds = new HashSet<>(intList(request.getRetainStudentIds()));
    Set<Integer> excludedIds = new HashSet<>(intList(request.getExcludeStudentIds()));
    Set<Integer> existingTargetStudentIds =
        studentStandardRepository
            .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.targetYear())
            .stream()
            .map(mapping -> mapping.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    List<StudentStandard> mappingsToCreate = new ArrayList<>();
    List<Map<String, Object>> skipped = new ArrayList<>();
    for (StudentStandard source : sourceMappings) {
      planStudentYearMapping(
          source,
          standardMap,
          ruleMap,
          retainIds,
          excludedIds,
          existingTargetStudentIds,
          targetYear,
          targetStandards,
          mappingsToCreate,
          skipped);
    }
    return new StudentYearMappingPlan(mappingsToCreate, skipped);
  }

  private void planStudentYearMapping(
      StudentStandard source,
      Map<Integer, Integer> standardMap,
      Map<Integer, Integer> ruleMap,
      Set<Integer> retainIds,
      Set<Integer> excludedIds,
      Set<Integer> existingTargetStudentIds,
      com.ellifo.backend.entity.AcademicYear targetYear,
      Map<Integer, Standard> targetStandards,
      List<StudentStandard> mappingsToCreate,
      List<Map<String, Object>> skipped) {
      Integer sid = source.getStudent().getId();
      if (excludedIds.contains(sid)) {
        skipped.add(Map.of("student_id", sid, "reason", "excluded"));
        return;
      }
      Integer next =
          retainIds.contains(sid)
              ? source.getStandard().getId()
              : ruleMap.get(source.getStandard().getId());
      if (next == null) {
        skipped.add(Map.of("student_id", sid, "reason", "graduated"));
        return;
      }
      if (existingTargetStudentIds.contains(sid)) {
        skipped.add(Map.of("student_id", sid, "reason", "duplicate target mapping"));
        return;
      }
      Integer targetId = standardMap.get(next);
      if (targetId == null) {
        skipped.add(Map.of("student_id", sid, "reason", "next class does not exist"));
        return;
      }
      StudentStandard copy = new StudentStandard();
      copy.setStudent(source.getStudent());
      copy.setOrganization(source.getOrganization());
      copy.setAcademicYear(targetYear);
      copy.setStandard(targetStandards.get(targetId));
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      mappingsToCreate.add(copy);
      existingTargetStudentIds.add(sid);
  }

  private Map<String, Object> studentYearMappingReport(
      List<Integer> createdMappingIds, List<Map<String, Object>> skipped) {
    return Map.of(
        "summary",
        Map.of("created", createdMappingIds.size(), "skipped", skipped.size()),
        "created_mapping_ids",
        createdMappingIds,
        "skipped",
        skipped);
  }

  private record StudentYearMappingPlan(
      List<StudentStandard> mappingsToCreate, List<Map<String, Object>> skipped) {}

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> subjectMigrationPreview(com.ellifo.backend.dto.MigrationRequestDto request) {
    YearPair pair = yearPair(request);
    List<Integer> selected = intList(request.getSubjectIds());
    List<Subject> source =
        subjectRepository
            .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.sourceYear())
            .stream()
            .filter(s -> selected.isEmpty() || selected.contains(s.getId()))
            .toList();
    Map<Integer, Integer> standards =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), false);
    List<Map<String, Object>> planned = new ArrayList<>(),
        duplicates = new ArrayList<>(),
        unmapped = new ArrayList<>();
    List<Subject> target =
        subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(
            pair.organizationId(), pair.targetYear());
    for (Subject s : source) {
      appendSubjectMigrationPreviewRow(s, target, standards, planned, duplicates, unmapped);
    }
    return ApiResponseDto.success(
        "Subject migration preview completed",
        Map.of(
            "source_academic_year_id",
            pair.sourceYear(),
            "target_academic_year_id",
            pair.targetYear(),
            "planned",
            planned,
            "duplicates",
            duplicates,
            "unmapped",
            unmapped,
            "count",
            planned.size()));
  }

  /** Classifies one subject as unmapped, already present, or ready for year migration. */
  private void appendSubjectMigrationPreviewRow(
      Subject source,
      List<Subject> targetSubjects,
      Map<Integer, Integer> targetStandardIds,
      List<Map<String, Object>> planned,
      List<Map<String, Object>> duplicates,
      List<Map<String, Object>> unmapped) {
    Integer targetStandardId = source.getStandard() == null
        ? null
        : targetStandardIds.get(source.getStandard().getId());
    if (source.getStandard() != null && targetStandardId == null) {
      unmapped.add(Map.of(
          "subject_id", source.getId(), "reason", "Class not migrated to the target year"));
      return;
    }
    boolean exists = targetSubjects.stream().anyMatch(target ->
        Objects.equals(target.getStandard() == null ? null : target.getStandard().getId(), targetStandardId)
            && Objects.equals(target.getCode() == null ? "" : target.getCode().toLowerCase(Locale.ROOT),
                source.getCode() == null ? "" : source.getCode().toLowerCase(Locale.ROOT))
            && Objects.equals(target.getName().toLowerCase(Locale.ROOT),
                source.getName().toLowerCase(Locale.ROOT)));
    if (exists) {
      duplicates.add(Map.of("subject_id", source.getId(), "name", source.getName()));
      return;
    }
    planned.add(Map.of(
        "source_subject_id", source.getId(),
        "name", source.getName(),
        "target_standard_id", targetStandardId == null ? 0 : targetStandardId));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeSubjectMigration(com.ellifo.backend.dto.MigrationRequestDto request) {
    YearPair pair = yearPair(request);
    Map<Integer, Integer> standards =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), true);
    List<Integer> selected = intList(request.getSubjectIds()),
        remove = intList(request.getRemoveSubjectIds());
    Integer historyId = insertHistory("subjects", request);
    List<Subject> sourceSubjects = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(
        pair.organizationId(), pair.sourceYear());
    List<Subject> targetSubjects = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(
        pair.organizationId(), pair.targetYear());
    Set<String> targetKeys = targetSubjects.stream()
        .map(subject -> subjectCopyKey(subject, subject.getStandard()))
        .collect(java.util.stream.Collectors.toSet());
    Map<Integer, Standard> targetStandards = standardRepository
        .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.targetYear())
        .stream().collect(java.util.stream.Collectors.toMap(Standard::getId, standard -> standard));
    var targetAcademicYear = academicYearService.findInOrganization(
        pair.targetYear(), pair.organizationId()).orElseThrow();
    List<Subject> copies = new ArrayList<>();
    for (Subject s : sourceSubjects) {
      if ((!selected.isEmpty() && !selected.contains(s.getId())) || remove.contains(s.getId()))
        continue;
      Integer targetStandard =
          s.getStandard() == null ? null : standards.get(s.getStandard().getId());
      if (s.getStandard() != null && targetStandard == null) continue;
      Standard mappedStandard = targetStandard == null ? null : targetStandards.get(targetStandard);
      String targetKey = subjectCopyKey(s, mappedStandard);
      if (!targetKeys.add(targetKey)) continue;
      Subject copy = new Subject();
      copy.setOrganization(s.getOrganization());
      copy.setAcademicYear(targetAcademicYear);
      copy.setStandard(mappedStandard);
      copy.setName(s.getName());
      copy.setCode(s.getCode());
      copy.setDescription(s.getDescription());
      copy.setActive(s.isActive());
      copy.setElective(s.isElective());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      copies.add(copy);
    }
    List<Integer> created = subjectRepository.saveAll(copies).stream().map(Subject::getId).toList();
    Map<String, Object> report = Map.of("created", created.size(), "created_subject_ids", created);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Subjects migrated successfully", report);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> teacherMigrationPreview(com.ellifo.backend.dto.MigrationRequestDto request) {
    YearPair pair = yearPair(request);
    Map<Integer, Integer> standards =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), false);
    Map<Integer, Integer> subjects =
        subjectMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), standards);
    Set<Integer> standardFilter = new HashSet<>(intList(request.getStandardIds())),
        subjectFilter = new HashSet<>(intList(request.getSubjectIds())),
        teacherFilter = new HashSet<>(intList(request.getTeacherIds()));
    List<Map<String, Object>> planned = new ArrayList<>(),
        unmapped = new ArrayList<>(),
        duplicates = new ArrayList<>();
    List<TeacherStandardSubject> target =
        teacherAssignmentRepository.findAllByOrganization_Id(pair.organizationId()).stream()
            .filter(
                a ->
                    a.getAcademicYear() != null
                        && pair.targetYear().equals(a.getAcademicYear().getId()))
            .toList();
    List<TeacherStandardSubject> sourceAssignments =
        teacherAssignmentRepository.findAllByOrganization_Id(pair.organizationId());
    for (var a : sourceAssignments) {
      if (a.getAcademicYear() == null || !pair.sourceYear().equals(a.getAcademicYear().getId()))
        continue;
      if (!standardFilter.isEmpty()
          && (a.getStandard() == null || !standardFilter.contains(a.getStandard().getId())))
        continue;
      if (!subjectFilter.isEmpty()
          && (a.getSubject() == null || !subjectFilter.contains(a.getSubject().getId()))) continue;
      if (!teacherFilter.isEmpty() && !teacherFilter.contains(a.getUser().getId())) continue;
      appendTeacherMigrationPreviewRow(a, target, standards, subjects, planned, duplicates, unmapped);
    }
    return ApiResponseDto.success(
        "Teacher assignment migration preview completed",
        Map.of(
            "planned",
            planned,
            "duplicates",
            duplicates,
            "unmapped",
            unmapped,
            "count",
            planned.size()));
  }

  /** Classifies one teacher assignment against the mapped target class and subject. */
  private void appendTeacherMigrationPreviewRow(
      TeacherStandardSubject source,
      List<TeacherStandardSubject> targetAssignments,
      Map<Integer, Integer> targetStandardIds,
      Map<Integer, Integer> targetSubjectIds,
      List<Map<String, Object>> planned,
      List<Map<String, Object>> duplicates,
      List<Map<String, Object>> unmapped) {
    Integer standardId = source.getStandard() == null
        ? null
        : targetStandardIds.get(source.getStandard().getId());
    Integer subjectId = source.getSubject() == null
        ? null
        : targetSubjectIds.get(source.getSubject().getId());
    if ((source.getStandard() != null && standardId == null)
        || (source.getSubject() != null && subjectId == null)) {
      unmapped.add(Map.of(
          "source_id", source.getId(), "reason", "Class or subject not mapped to target year"));
      return;
    }
    boolean exists = targetAssignments.stream().anyMatch(target ->
        Objects.equals(target.getUser().getId(), source.getUser().getId())
            && Objects.equals(target.getStandard() == null ? null : target.getStandard().getId(), standardId)
            && Objects.equals(target.getSubject() == null ? null : target.getSubject().getId(), subjectId)
            && Objects.equals(target.getType(), source.getType())
            && target.isClassTeacher() == source.isClassTeacher());
    if (exists) {
      duplicates.add(Map.of("source_id", source.getId(), "reason", "duplicate target assignment exists"));
      return;
    }
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("source_id", source.getId());
    item.put("user_id", source.getUser().getId());
    item.put("standard_id", standardId);
    item.put("subject_id", subjectId);
    item.put("type", source.getType());
    item.put("class_teacher", source.isClassTeacher());
    planned.add(item);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeTeacherMigration(com.ellifo.backend.dto.MigrationRequestDto request) {
    YearPair pair = yearPair(request);
    List<Map<String, Object>> planned = plannedTeacherAssignments(request);
    Integer historyId = insertHistory("teacher-assignments", request);
    Map<Integer, TeacherStandardSubject> sourceAssignments = teacherAssignmentRepository
        .findAllByOrganization_Id(pair.organizationId()).stream()
        .collect(java.util.stream.Collectors.toMap(TeacherStandardSubject::getId, a -> a));
    Map<Integer, Standard> targetStandards = loadTargetStandards(pair.organizationId(), planned);
    Map<Integer, Subject> targetSubjects = loadTargetSubjects(pair.organizationId(), planned);
    var targetAcademicYear = academicYearService.findInOrganization(
        pair.targetYear(), pair.organizationId()).orElseThrow();
    List<TeacherStandardSubject> copies = prepareTeacherAssignmentCopies(
        planned, sourceAssignments, targetStandards, targetSubjects, targetAcademicYear);
    List<Integer> created = teacherAssignmentRepository.saveAll(copies).stream()
        .map(TeacherStandardSubject::getId).toList();
    Map<String, Object> report =
        Map.of("created", created.size(), "created_assignment_ids", created);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Teacher assignments migrated successfully", report);
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> plannedTeacherAssignments(com.ellifo.backend.dto.MigrationRequestDto request) {
    Object planned = castMap(teacherMigrationPreview(request).data()).get("planned");
    return planned instanceof List<?> rows
        ? rows.stream().filter(Map.class::isInstance).map(row -> (Map<String, Object>) row).toList()
        : List.of();
  }

  private Map<Integer, Standard> loadTargetStandards(Integer organizationId, List<Map<String, Object>> planned) {
    List<Integer> ids = planned.stream().map(item -> parseInteger(item.get("standard_id")))
        .filter(Objects::nonNull).distinct().toList();
    return standardRepository.findAllByOrganization_IdAndIdIn(organizationId, ids).stream()
        .collect(java.util.stream.Collectors.toMap(Standard::getId, standard -> standard));
  }

  private Map<Integer, Subject> loadTargetSubjects(Integer organizationId, List<Map<String, Object>> planned) {
    List<Integer> ids = planned.stream().map(item -> parseInteger(item.get("subject_id")))
        .filter(Objects::nonNull).distinct().toList();
    return subjectRepository.findAllByOrganization_IdAndIdIn(organizationId, ids).stream()
        .collect(java.util.stream.Collectors.toMap(Subject::getId, subject -> subject));
  }

  private List<TeacherStandardSubject> prepareTeacherAssignmentCopies(
      List<Map<String, Object>> planned,
      Map<Integer, TeacherStandardSubject> sourceAssignments,
      Map<Integer, Standard> targetStandards,
      Map<Integer, Subject> targetSubjects,
      com.ellifo.backend.entity.AcademicYear targetAcademicYear) {
    List<TeacherStandardSubject> copies = new ArrayList<>();
    for (Map<String, Object> row : planned) {
      TeacherStandardSubject source = sourceAssignments.get(parseInteger(row.get("source_id")));
      if (source == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Source assignment not found");
      Integer standardId = parseInteger(row.get("standard_id")), subjectId = parseInteger(row.get("subject_id"));
      if (standardId != null && !targetStandards.containsKey(standardId))
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Target standard not found");
      if (subjectId != null && !targetSubjects.containsKey(subjectId))
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Target subject not found");
      TeacherStandardSubject copy = new TeacherStandardSubject();
      copy.setOrganization(source.getOrganization());
      copy.setUser(source.getUser());
      copy.setAcademicYear(targetAcademicYear);
      copy.setStandard(standardId == null ? null : targetStandards.get(standardId));
      copy.setSubject(subjectId == null ? null : targetSubjects.get(subjectId));
      copy.setType(source.getType());
      copy.setClassTeacher(source.isClassTeacher());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      copies.add(copy);
    }
    return copies;
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> fullYearMigration(com.ellifo.backend.dto.MigrationRequestDto request) {
    ApiResponseDto<Map<String, Object>> academic = executeAcademic(request);
    ApiResponseDto<Map<String, Object>> students = executeStudentYearMappings(request);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("academic", academic.data());
    result.put("students", students.data());
    return ApiResponseDto.success("Full academic year migration completed", result);
  }

  private YearPair yearPair(com.ellifo.backend.dto.MigrationRequestDto request) {
    Integer org = currentUserService.organizationId(),
        source = request.getSourceAcademicYearId(),
        target = request.getTargetAcademicYearId();
    if (source.equals(target))
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Source and target academic years must differ");
    academicYearService
        .findInOrganization(source, org)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Source academic year not found"));
    academicYearService
        .findInOrganization(target, org)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Target academic year not found"));
    return new YearPair(org, source, target);
  }

  private Map<Integer, Integer> yearStandardMap(
      Integer org, Integer sourceYear, Integer targetYear, boolean create) {
    Map<String, Standard> targetByKey = new HashMap<>();
    List<Standard> targets =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    targets.forEach(target -> targetByKey.put(classKey(target), target));
    List<Standard> sources =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
    List<Standard> additions = new ArrayList<>();
    if (create) {
      var academicYear = academicYearService.findInOrganization(targetYear, org).orElseThrow();
      for (Standard source : sources) {
        String key = classKey(source);
        if (targetByKey.containsKey(key)) continue;
        Standard addition = copyStandardEntity(source, academicYear);
        targetByKey.put(key, addition);
        additions.add(addition);
      }
      standardRepository.saveAll(additions);
    }
    Map<Integer, Integer> result = new HashMap<>();
    for (Standard source : sources) {
      Standard target = targetByKey.get(classKey(source));
      result.put(source.getId(), target == null ? null : target.getId());
    }
    return result;
  }

  private Map<Integer, Integer> subjectMap(
      Integer org, Integer sourceYear, Integer targetYear, Map<Integer, Integer> standards) {
    List<Subject> targets =
        subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    Map<Integer, Integer> result = new HashMap<>();
    for (Subject source :
        subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear)) {
      Integer targetStandard =
          source.getStandard() == null ? null : standards.get(source.getStandard().getId());
      Subject match =
          targets.stream()
              .filter(
                  t ->
                      Objects.equals(
                              t.getStandard() == null ? null : t.getStandard().getId(),
                              targetStandard)
                          && Objects.equals(t.getCode(), source.getCode())
                          && Objects.equals(t.getName(), source.getName()))
              .findFirst()
              .orElse(null);
      result.put(source.getId(), match == null ? null : match.getId());
    }
    return result;
  }

  private record YearPair(Integer organizationId, Integer sourceYear, Integer targetYear) {}

  private Map<String, Object> history(Integer id) {
    return migrationHistoryRepository
        .findByIdAndOrganizationId(id, currentUserService.organizationId())
        .map(this::historyMap)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Migration not found"));
  }

  private Map<String, Object> historyMap(MigrationHistory history) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", history.getId());
    row.put("organization_id", history.getOrganizationId());
    row.put("type", history.getType());
    row.put("initiated_by", history.getInitiatedBy());
    row.put("status", history.getStatus());
    row.put("params", history.getParams());
    row.put("report", history.getReport());
    row.put("error_message", history.getErrorMessage());
    row.put("created_at", history.getCreatedAt());
    row.put("updated_at", history.getUpdatedAt());
    return row;
  }

  private Map<String, Object> promotionRuleMap(PromotionRule rule) {
    Standard source =
        standardRepository
            .findByIdAndOrganization_Id(rule.getStandardId(), rule.getOrganizationId())
            .orElse(null);
    Standard target =
        rule.getNextStandardId() == null
            ? null
            : standardRepository
                .findByIdAndOrganization_Id(rule.getNextStandardId(), rule.getOrganizationId())
                .orElse(null);
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", rule.getId());
    row.put("organization_id", rule.getOrganizationId());
    row.put("standard_id", rule.getStandardId());
    row.put("next_standard_id", rule.getNextStandardId());
    row.put("class_name", source == null ? null : source.getClassName());
    row.put("section", source == null ? null : source.getSection());
    row.put("stream", source == null ? null : source.getStream());
    row.put("next_class_name", target == null ? null : target.getClassName());
    row.put("next_section", target == null ? null : target.getSection());
    row.put("next_stream", target == null ? null : target.getStream());
    return row;
  }

  private Map<String, Object> asMap(Object value) {
    if (!(value instanceof Map<?, ?> source)) return Map.of();
    Map<String, Object> result = new LinkedHashMap<>();
    source.forEach((k, v) -> result.put(String.valueOf(k), v));
    return result;
  }

  private Integer insertHistory(String type, com.ellifo.backend.dto.MigrationRequestDto request) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("source_academic_year_id", request.getSourceAcademicYearId());
    params.put("target_academic_year_id", request.getTargetAcademicYearId());
    params.put("source_standard_id", request.getSourceStandardId());
    params.put("target_standard_id", request.getTargetStandardId());
    params.put("student_ids", request.getStudentIds());
    params.put("subject_ids", request.getSubjectIds());
    params.put("standard_ids", request.getStandardIds());
    params.put("teacher_ids", request.getTeacherIds());
    MigrationHistory history = new MigrationHistory();
    history.setOrganizationId(currentUserService.organizationId());
    history.setType(type);
    history.setInitiatedBy(currentUserService.userId());
    history.setStatus("COMPLETED");
    history.setParams(params);
    history.setCreatedAt(Instant.now());
    history.setUpdatedAt(Instant.now());
    return migrationHistoryRepository.save(history).getId();
  }

  private void finishHistory(Integer id, String status, Object report, String error) {
    MigrationHistory history =
        migrationHistoryRepository
            .findByIdAndOrganizationId(id, currentUserService.organizationId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Migration not found"));
    history.setStatus(status);
    history.setReport(asMap(report));
    history.setErrorMessage(error);
    history.setUpdatedAt(Instant.now());
    migrationHistoryRepository.save(history);
  }

  private Params params(com.ellifo.backend.dto.MigrationRequestDto request) {
    Integer sourceYear = request.getSourceAcademicYearId(),
        targetYear = request.getTargetAcademicYearId();
    Integer sourceStandard = request.getSourceStandardId(),
        targetStandard = request.getTargetStandardId();
    return new Params(currentUserService.organizationId(), sourceYear, targetYear, sourceStandard, targetStandard);
  }

  private void validateYears(Params p) {
    if (p.sourceYearId().equals(p.targetYearId()))
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Source and target academic years must differ");
    academicYearService
        .findInOrganization(p.sourceYearId(), p.organizationId())
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Source academic year not found"));
    academicYearService
        .findInOrganization(p.targetYearId(), p.organizationId())
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Target academic year not found"));
    standardRepository
        .findByIdAndOrganization_Id(p.sourceStandardId(), p.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source standard not found"));
    standardRepository
        .findByIdAndOrganization_Id(p.targetStandardId(), p.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target standard not found"));
  }

  private Standard resolveTarget(
      Integer org, Integer requestedId, Integer targetYear, boolean create) {
    Standard selected =
        standardRepository
            .findByIdAndOrganization_Id(requestedId, org)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Target standard not found"));
    if (selected.getAcademicYear() != null && selected.getAcademicYear().getId().equals(targetYear))
      return selected;
    List<Standard> matches =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear).stream()
            .filter(s -> classKey(s).equals(classKey(selected)))
            .toList();
    if (!matches.isEmpty()) return matches.get(0);
    if (!create) return null;
    Standard copy = new Standard();
    copy.setOrganization(selected.getOrganization());
    copy.setAcademicYear(academicYearService.findInOrganization(targetYear, org).orElseThrow());
    copy.setClassName(selected.getClassName());
    copy.setSection(selected.getSection());
    copy.setStream(selected.getStream());
    copy.setRoomName(selected.getRoomName());
    return standardRepository.save(copy);
  }

  private Standard copyStandardEntity(Standard source, com.ellifo.backend.entity.AcademicYear targetYear) {
    Standard copy = new Standard();
    copy.setOrganization(source.getOrganization());
    copy.setAcademicYear(targetYear);
    copy.setClassName(source.getClassName());
    copy.setSection(source.getSection());
    copy.setStream(source.getStream());
    copy.setRoomName(source.getRoomName());
    return copy;
  }

  private String classKey(Standard s) {
    return (s.getClassName() + "|" + s.getSection() + "|" + s.getStream()).toLowerCase(Locale.ROOT);
  }

  private com.ellifo.backend.entity.Student jdbcStudent(Integer id, Integer org) {
    return studentRepository
        .findByIdAndOrganization_Id(id, org)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
  }

  private Integer parseInteger(Object value) {
    if (value instanceof Number n) return n.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (Exception ex) {
      return null;
    }
  }

  private List<Integer> intList(List<Integer> values) {
    return values == null ? List.of() : values;
  }

  private List<Integer> intList(Object values) {
    if (!(values instanceof List<?> items)) return List.of();
    return items.stream().map(this::parseInteger).filter(Objects::nonNull).distinct().toList();
  }

  private Map<String, Object> castMap(Map<?, ?> map) {
    Map<String, Object> result = new LinkedHashMap<>();
    map.forEach((k, v) -> result.put(String.valueOf(k), v));
    return result;
  }

  private String joinMigrationValues(Object... values) {
    return Arrays.stream(values)
        .filter(Objects::nonNull)
        .map(Object::toString)
        .filter(s -> !s.isBlank())
        .collect(java.util.stream.Collectors.joining(" "));
  }

  private record Params(
      Integer organizationId,
      Integer sourceYearId,
      Integer targetYearId,
      Integer sourceStandardId,
      Integer targetStandardId) {}
}
