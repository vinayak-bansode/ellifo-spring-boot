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
    Integer org = currentUserService.organizationId();
    List<MigrationHistory> histories =
        migrationHistoryRepository.findAllByOrganizationIdOrderByCreatedAtDesc(org);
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
    List<Map<String, Object>> rows =
        promotionRuleRepository.findAllByOrganizationId(org).stream()
            .filter(
                rule -> {
                  Standard standard =
                      standardRepository
                          .findByIdAndOrganization_Id(rule.getStandardId(), org)
                          .orElse(null);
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
      List<Map<String, Object>> rules) {
    if (rules == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rules must be an array");
    Integer org = currentUserService.organizationId();
    Set<Integer> years = new HashSet<>();
    for (Map<String, Object> rule : rules) {
      Integer standardId = integer(rule.get("standard_id"));
      if (standardId == null)
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "standard_id is required");
      Standard standard =
          standardRepository
              .findByIdAndOrganization_Id(standardId, org)
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
      if (standard.getAcademicYear() != null) years.add(standard.getAcademicYear().getId());
    }
    if (!years.isEmpty()) {
      List<Integer> standardIds =
          years.stream()
              .flatMap(
                  year ->
                      standardRepository
                          .findAllByOrganization_IdAndAcademicYear_Id(org, year)
                          .stream())
              .map(Standard::getId)
              .toList();
      if (!standardIds.isEmpty())
        promotionRuleRepository.deleteAllByOrganizationIdAndStandardIdIn(org, standardIds);
    }
    for (Map<String, Object> rule : rules) {
      Integer source = integer(rule.get("standard_id")),
          target = integer(rule.get("next_standard_id"));
      if (target != null)
        standardRepository
            .findByIdAndOrganization_Id(target, org)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Next standard not found"));
      PromotionRule promotionRule = new PromotionRule();
      promotionRule.setOrganizationId(org);
      promotionRule.setStandardId(source);
      promotionRule.setNextStandardId(target);
      promotionRule.setCreatedAt(Instant.now());
      promotionRule.setUpdatedAt(Instant.now());
      promotionRuleRepository.save(promotionRule);
    }
    return promotionRules(null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> studentPreview(Map<String, Object> request) {
    Params p = params(request);
    validateYears(p);
    List<Integer> ids = intList(request.get("student_ids"));
    if (ids.isEmpty())
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "At least one student must be selected");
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
      if (existing.contains(studentId))
        skipped.add(
            Map.of(
                "student_id", studentId, "reason", "Student already has mapping in target year"));
      else
        promotions.add(
            Map.of(
                "student_id",
                studentId,
                "student_name",
                mapping.getStudent().getFirstName() + " " + mapping.getStudent().getLastName(),
                "roll_number",
                mapping.getStudent().getRollNumber() == null
                    ? ""
                    : mapping.getStudent().getRollNumber(),
                "current_standard_id",
                p.sourceStandardId(),
                "target_standard_id",
                target == null ? 0 : target.getId(),
                "target_class_pending",
                target == null));
    }
    for (Integer id : ids)
      if (!sourceIds.contains(id))
        skipped.add(Map.of("student_id", id, "reason", "Not in the source class for that year"));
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

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeStudents(Map<String, Object> request) {
    Params p = params(request);
    validateYears(p);
    List<Integer> ids = intList(request.get("student_ids"));
    if (ids.isEmpty())
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "At least one student must be selected");
    Standard target =
        resolveTarget(p.organizationId(), p.targetStandardId(), p.targetYearId(), true);
    Integer migrationId = insertHistory("student-mappings", request);
    Set<Integer> sourceIds =
        studentStandardRepository
            .findAllByOrganization_IdAndAcademicYear_IdAndStandard_Id(
                p.organizationId(), p.sourceYearId(), p.sourceStandardId())
            .stream()
            .map(mapping -> mapping.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    List<Integer> created = new ArrayList<>();
    List<Map<String, Object>> failed = new ArrayList<>();
    for (Integer studentId : ids) {
      if (!sourceIds.contains(studentId)) {
        failed.add(
            Map.of("student_id", studentId, "reason", "Not in the source class for that year"));
        continue;
      }
      if (studentStandardRepository.existsByStudent_IdAndOrganization_IdAndAcademicYear_Id(
          studentId, p.organizationId(), p.targetYearId())) {
        failed.add(
            Map.of(
                "student_id",
                studentId,
                "reason",
                "Student already has mapping in target academic year"));
        continue;
      }
      StudentStandard mapping = new StudentStandard();
      mapping.setStudent(jdbcStudent(studentId, p.organizationId()));
      mapping.setStandard(target);
      mapping.setAcademicYear(
          academicYearService
              .findInOrganization(p.targetYearId(), p.organizationId())
              .orElseThrow());
      mapping.setOrganization(target.getOrganization());
      mapping.setCreatedAt(Instant.now());
      mapping.setUpdatedAt(Instant.now());
      created.add(studentStandardRepository.save(mapping).getId());
    }
    Map<String, Object> report = new LinkedHashMap<>();
    report.put(
        "summary",
        Map.of(
            "total_students",
            ids.size(),
            "successful",
            created.size(),
            "failed",
            failed.size(),
            "source_academic_year_id",
            p.sourceYearId(),
            "target_academic_year_id",
            p.targetYearId(),
            "source_standard_id",
            p.sourceStandardId(),
            "target_standard_id",
            target.getId()));
    report.put("mappings_created", created.size());
    report.put("created_mapping_ids", created);
    report.put("failed_students", failed);
    report.put("created_standard_ids", List.of());
    finishHistory(migrationId, "COMPLETED", report, null);
    return ApiResponseDto.success("Student mappings migrated successfully", report);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> standardsPreview(Map<String, Object> request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = required(request, "source_academic_year_id"),
        targetYear = required(request, "target_academic_year_id");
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
  public ApiResponseDto<Map<String, Object>> executeStandards(Map<String, Object> request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = required(request, "source_academic_year_id"),
        targetYear = required(request, "target_academic_year_id");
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
    Set<String> keys = new HashSet<>();
    target.forEach(s -> keys.add(classKey(s)));
    List<Integer> created = new ArrayList<>();
    for (Standard s : source)
      if (keys.add(classKey(s))) {
        Standard copy = new Standard();
        copy.setOrganization(s.getOrganization());
        copy.setAcademicYear(s.getAcademicYear());
        copy.setClassName(s.getClassName());
        copy.setSection(s.getSection());
        copy.setStream(s.getStream());
        copy.setRoomName(s.getRoomName());
        copy.setAcademicYear(academicYearService.findInOrganization(targetYear, org).orElseThrow());
        created.add(standardRepository.save(copy).getId());
      }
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
  public ApiResponseDto<Map<String, Object>> academicPreview(Map<String, Object> request) {
    Map<String, Object> standardData = standardsPreview(request).data();
    int org = currentUserService.organizationId();
    Integer sourceYear = required(request, "source_academic_year_id"),
        targetYear = required(request, "target_academic_year_id");
    List<Standard> sources =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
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
  public ApiResponseDto<Map<String, Object>> executeAcademic(Map<String, Object> request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = required(request, "source_academic_year_id"),
        targetYear = required(request, "target_academic_year_id");
    Map<String, Object> include =
        request.get("include") instanceof Map<?, ?> raw ? castMap(raw) : Map.of();
    Integer historyId = insertHistory("academic", request);
    List<Standard> sourceStandards =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear);
    List<Standard> targetStandards =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    Map<String, Standard> targetByKey = new HashMap<>();
    targetStandards.forEach(s -> targetByKey.put(classKey(s), s));
    List<Integer> createdStandardIds = new ArrayList<>();
    for (Standard source : sourceStandards) {
      if (targetByKey.containsKey(classKey(source))) continue;
      Standard copy = copyStandard(source, targetYear, org);
      createdStandardIds.add(copy.getId());
      targetByKey.put(classKey(copy), copy);
    }
    List<Integer> createdSubjectIds = new ArrayList<>();
    Map<Integer, Integer> subjectMap = new HashMap<>();
    if (Boolean.TRUE.equals(include.getOrDefault("subjects", true))) {
      for (var source :
          subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear)) {
        Standard targetStandard =
            source.getStandard() == null ? null : targetByKey.get(classKey(source.getStandard()));
        var existing =
            subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear).stream()
                .filter(
                    s ->
                        Objects.equals(
                            s.getStandard() == null ? null : s.getStandard().getId(),
                            targetStandard == null ? null : targetStandard.getId()))
                .filter(
                    s ->
                        source.getCode() != null && !source.getCode().isBlank()
                            ? source.getCode().equalsIgnoreCase(s.getCode())
                            : source.getName().equalsIgnoreCase(s.getName()))
                .findFirst()
                .orElse(null);
        if (existing != null) {
          subjectMap.put(source.getId(), existing.getId());
          continue;
        }
        var copy = new com.ellifo.backend.entity.Subject();
        copy.setOrganization(source.getOrganization());
        copy.setAcademicYear(academicYearService.findInOrganization(targetYear, org).orElseThrow());
        copy.setStandard(targetStandard);
        copy.setName(source.getName());
        copy.setCode(source.getCode());
        copy.setDescription(source.getDescription());
        copy.setActive(source.isActive());
        copy.setElective(source.isElective());
        copy.setCreatedAt(Instant.now());
        copy.setUpdatedAt(Instant.now());
        copy = subjectRepository.save(copy);
        createdSubjectIds.add(copy.getId());
        subjectMap.put(source.getId(), copy.getId());
      }
    }
    List<Integer> createdAssignmentIds = new ArrayList<>();
    if (Boolean.TRUE.equals(include.getOrDefault("teacher_assignments", true))) {
      for (var source : teacherAssignmentRepository.findAllByOrganization_Id(org)) {
        if (source.getAcademicYear() == null
            || !sourceYear.equals(source.getAcademicYear().getId())) continue;
        Standard targetStandard =
            source.getStandard() == null ? null : targetByKey.get(classKey(source.getStandard()));
        Integer targetSubjectId =
            source.getSubject() == null ? null : subjectMap.get(source.getSubject().getId());
        var existing =
            teacherAssignmentRepository.findAllByOrganization_Id(org).stream()
                .anyMatch(
                    a ->
                        a.getAcademicYear() != null
                            && targetYear.equals(a.getAcademicYear().getId())
                            && Objects.equals(a.getUser().getId(), source.getUser().getId())
                            && Objects.equals(
                                a.getStandard() == null ? null : a.getStandard().getId(),
                                targetStandard == null ? null : targetStandard.getId())
                            && Objects.equals(
                                a.getSubject() == null ? null : a.getSubject().getId(),
                                targetSubjectId));
        if (existing) continue;
        var copy = new com.ellifo.backend.entity.TeacherStandardSubject();
        copy.setOrganization(source.getOrganization());
        copy.setUser(source.getUser());
        copy.setAcademicYear(academicYearService.findInOrganization(targetYear, org).orElseThrow());
        copy.setStandard(targetStandard);
        copy.setSubject(
            targetSubjectId == null
                ? null
                : subjectRepository.findByIdAndOrganization_Id(targetSubjectId, org).orElse(null));
        copy.setType(source.getType());
        copy.setClassTeacher(source.isClassTeacher());
        copy.setCreatedAt(Instant.now());
        copy.setUpdatedAt(Instant.now());
        createdAssignmentIds.add(teacherAssignmentRepository.save(copy).getId());
      }
    }
    Map<String, Object> report = new LinkedHashMap<>();
    report.put(
        "standards",
        Map.of(
            "summary",
            Map.of(
                "created",
                createdStandardIds.size(),
                "existing",
                sourceStandards.size() - createdStandardIds.size()),
            "created_standard_ids",
            createdStandardIds));
    report.put(
        "subjects",
        Map.of(
            "summary",
            Map.of("created", createdSubjectIds.size(), "existing", 0),
            "created_subject_ids",
            createdSubjectIds));
    report.put(
        "skills",
        Map.of(
            "summary", Map.of("created", 0, "in_source_year", 0), "created_skill_ids", List.of()));
    report.put(
        "teacher_assignments",
        Map.of(
            "summary",
            Map.of("copied", createdAssignmentIds.size()),
            "created_assignment_ids",
            createdAssignmentIds));
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Academic migration completed", report);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> rollback(Integer id) {
    Map<String, Object> row = history(id);
    if (!"COMPLETED".equals(row.get("status")))
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only completed migrations can be rolled back");
    Map<String, Object> report = row.get("report") instanceof Map<?, ?> m ? castMap(m) : Map.of();
    if ("student-mappings".equals(row.get("type"))) {
      List<Integer> ids = intList(report.get("created_mapping_ids"));
      ids.forEach(
          mappingId ->
              studentStandardRepository
                  .findByIdAndOrganization_Id(mappingId, currentUserService.organizationId())
                  .ifPresent(studentStandardRepository::delete));
    } else if ("standards".equals(row.get("type"))) {
      List<Integer> ids = intList(report.get("created_standard_ids"));
      for (Integer standardId : ids) {
        if (studentStandardRepository.countByOrganization_IdAndStandard_Id(
                currentUserService.organizationId(), standardId)
            == 0)
          standardRepository
              .findByIdAndOrganization_Id(standardId, currentUserService.organizationId())
              .ifPresent(standardRepository::delete);
      }
    } else
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "This migration has no rollback plan recorded");
    finishHistory(id, "ROLLED_BACK", report, null);
    return ApiResponseDto.success(
        "Migration rolled back successfully", Map.of("rolled_back", true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> studentYearPreview(Map<String, Object> request) {
    YearPair pair = yearPair(request);
    Set<Integer> retain = new HashSet<>(intList(request.get("retain_student_ids"))),
        exclude = new HashSet<>(intList(request.get("exclude_student_ids")));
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
      Integer sid = mapping.getStudent().getId();
      if (exclude.contains(sid)) {
        skipped.add(Map.of("student_id", sid, "reason", "excluded"));
        continue;
      }
      Integer nextSource =
          retain.contains(sid)
              ? mapping.getStandard().getId()
              : promotions.get(mapping.getStandard().getId());
      if (nextSource == null) {
        graduated.add(
            Map.of("student_id", sid, "current_standard_id", mapping.getStandard().getId()));
        continue;
      }
      if (already.contains(sid)) {
        duplicates.add(
            Map.of("student_id", sid, "reason", "Student already has a class in the target year"));
        continue;
      }
      Integer target = standards.get(nextSource);
      planned.add(
          Map.of(
              "student_id",
              sid,
              "current_standard_id",
              mapping.getStandard().getId(),
              "source_next_standard_id",
              nextSource,
              "next_standard_id",
              target == null ? 0 : target,
              "target_class_pending",
              target == null,
              "student_status",
              mapping.getStudent().getStatus() == null ? "" : mapping.getStudent().getStatus()));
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

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeStudentYearMappings(
      Map<String, Object> request) {
    YearPair pair = yearPair(request);
    Map<Integer, Integer> standardMap =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), true);
    Map<Integer, Integer> ruleMap = new HashMap<>();
    promotionRuleRepository
        .findAllByOrganizationId(pair.organizationId())
        .forEach(r -> ruleMap.put(r.getStandardId(), r.getNextStandardId()));
    Set<Integer> retain = new HashSet<>(intList(request.get("retain_student_ids"))),
        exclude = new HashSet<>(intList(request.get("exclude_student_ids")));
    Set<Integer> existing =
        studentStandardRepository
            .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.targetYear())
            .stream()
            .map(m -> m.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    Integer historyId = insertHistory("student-mappings", request);
    List<Integer> created = new ArrayList<>();
    List<Map<String, Object>> skipped = new ArrayList<>();
    for (StudentStandard source :
        studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(
            pair.organizationId(), pair.sourceYear())) {
      Integer sid = source.getStudent().getId();
      if (exclude.contains(sid)) {
        skipped.add(Map.of("student_id", sid, "reason", "excluded"));
        continue;
      }
      Integer next =
          retain.contains(sid)
              ? source.getStandard().getId()
              : ruleMap.get(source.getStandard().getId());
      if (next == null) {
        skipped.add(Map.of("student_id", sid, "reason", "graduated"));
        continue;
      }
      if (existing.contains(sid)) {
        skipped.add(Map.of("student_id", sid, "reason", "duplicate target mapping"));
        continue;
      }
      Integer targetId = standardMap.get(next);
      if (targetId == null) {
        skipped.add(Map.of("student_id", sid, "reason", "next class does not exist"));
        continue;
      }
      StudentStandard copy = new StudentStandard();
      copy.setStudent(source.getStudent());
      copy.setOrganization(source.getOrganization());
      copy.setAcademicYear(
          academicYearService
              .findInOrganization(pair.targetYear(), pair.organizationId())
              .orElseThrow());
      copy.setStandard(
          standardRepository
              .findByIdAndOrganization_Id(targetId, pair.organizationId())
              .orElseThrow());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      created.add(studentStandardRepository.save(copy).getId());
      existing.add(sid);
    }
    Map<String, Object> report =
        Map.of(
            "summary",
            Map.of("created", created.size(), "skipped", skipped.size()),
            "created_mapping_ids",
            created,
            "skipped",
            skipped);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Student mappings migrated successfully", report);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> subjectMigrationPreview(Map<String, Object> request) {
    YearPair pair = yearPair(request);
    List<Integer> selected = intList(request.get("subject_ids"));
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
      Integer targetStandard =
          s.getStandard() == null ? null : standards.get(s.getStandard().getId());
      if (s.getStandard() != null && targetStandard == null) {
        unmapped.add(
            Map.of("subject_id", s.getId(), "reason", "Class not migrated to the target year"));
        continue;
      }
      boolean exists =
          target.stream()
              .anyMatch(
                  t ->
                      Objects.equals(
                              t.getStandard() == null ? null : t.getStandard().getId(),
                              targetStandard)
                          && Objects.equals(
                              t.getCode() == null ? "" : t.getCode().toLowerCase(Locale.ROOT),
                              s.getCode() == null ? "" : s.getCode().toLowerCase(Locale.ROOT))
                          && Objects.equals(
                              t.getName().toLowerCase(Locale.ROOT),
                              s.getName().toLowerCase(Locale.ROOT)));
      if (exists) {
        duplicates.add(Map.of("subject_id", s.getId(), "name", s.getName()));
        continue;
      }
      planned.add(
          Map.of(
              "source_subject_id",
              s.getId(),
              "name",
              s.getName(),
              "target_standard_id",
              targetStandard == null ? 0 : targetStandard));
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

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeSubjectMigration(Map<String, Object> request) {
    YearPair pair = yearPair(request);
    Map<Integer, Integer> standards =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), true);
    List<Integer> selected = intList(request.get("subject_ids")),
        remove = intList(request.get("remove_subject_ids"));
    Integer historyId = insertHistory("subjects", request);
    List<Integer> created = new ArrayList<>();
    for (Subject s :
        subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(
            pair.organizationId(), pair.sourceYear())) {
      if ((!selected.isEmpty() && !selected.contains(s.getId())) || remove.contains(s.getId()))
        continue;
      Integer targetStandard =
          s.getStandard() == null ? null : standards.get(s.getStandard().getId());
      if (s.getStandard() != null && targetStandard == null) continue;
      boolean exists =
          subjectRepository
              .findAllByOrganization_IdAndAcademicYear_Id(pair.organizationId(), pair.targetYear())
              .stream()
              .anyMatch(
                  t ->
                      Objects.equals(
                              t.getStandard() == null ? null : t.getStandard().getId(),
                              targetStandard)
                          && Objects.equals(t.getCode(), s.getCode())
                          && Objects.equals(t.getName(), s.getName()));
      if (exists) continue;
      Subject copy = new Subject();
      copy.setOrganization(s.getOrganization());
      copy.setAcademicYear(
          academicYearService
              .findInOrganization(pair.targetYear(), pair.organizationId())
              .orElseThrow());
      copy.setStandard(
          targetStandard == null
              ? null
              : standardRepository
                  .findByIdAndOrganization_Id(targetStandard, pair.organizationId())
                  .orElseThrow());
      copy.setName(s.getName());
      copy.setCode(s.getCode());
      copy.setDescription(s.getDescription());
      copy.setActive(s.isActive());
      copy.setElective(s.isElective());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      created.add(subjectRepository.save(copy).getId());
    }
    Map<String, Object> report = Map.of("created", created.size(), "created_subject_ids", created);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Subjects migrated successfully", report);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> teacherMigrationPreview(Map<String, Object> request) {
    YearPair pair = yearPair(request);
    Map<Integer, Integer> standards =
        yearStandardMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), false);
    Map<Integer, Integer> subjects =
        subjectMap(pair.organizationId(), pair.sourceYear(), pair.targetYear(), standards);
    Set<Integer> standardFilter = new HashSet<>(intList(request.get("standard_ids"))),
        subjectFilter = new HashSet<>(intList(request.get("subject_ids"))),
        teacherFilter = new HashSet<>(intList(request.get("teacher_ids")));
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
    for (var a : teacherAssignmentRepository.findAllByOrganization_Id(pair.organizationId())) {
      if (a.getAcademicYear() == null || !pair.sourceYear().equals(a.getAcademicYear().getId()))
        continue;
      if (!standardFilter.isEmpty()
          && (a.getStandard() == null || !standardFilter.contains(a.getStandard().getId())))
        continue;
      if (!subjectFilter.isEmpty()
          && (a.getSubject() == null || !subjectFilter.contains(a.getSubject().getId()))) continue;
      if (!teacherFilter.isEmpty() && !teacherFilter.contains(a.getUser().getId())) continue;
      Integer standard = a.getStandard() == null ? null : standards.get(a.getStandard().getId()),
          subject = a.getSubject() == null ? null : subjects.get(a.getSubject().getId());
      if ((a.getStandard() != null && standard == null)
          || (a.getSubject() != null && subject == null)) {
        unmapped.add(
            Map.of("source_id", a.getId(), "reason", "Class or subject not mapped to target year"));
        continue;
      }
      final Integer std = standard, sub = subject;
      boolean exists =
          target.stream()
              .anyMatch(
                  t ->
                      Objects.equals(t.getUser().getId(), a.getUser().getId())
                          && Objects.equals(
                              t.getStandard() == null ? null : t.getStandard().getId(), std)
                          && Objects.equals(
                              t.getSubject() == null ? null : t.getSubject().getId(), sub)
                          && Objects.equals(t.getType(), a.getType())
                          && t.isClassTeacher() == a.isClassTeacher());
      if (exists) {
        duplicates.add(
            Map.of("source_id", a.getId(), "reason", "duplicate target assignment exists"));
        continue;
      }
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("source_id", a.getId());
      item.put("user_id", a.getUser().getId());
      item.put("standard_id", standard);
      item.put("subject_id", subject);
      item.put("type", a.getType());
      item.put("class_teacher", a.isClassTeacher());
      planned.add(item);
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

  @Transactional
  public ApiResponseDto<Map<String, Object>> executeTeacherMigration(Map<String, Object> request) {
    YearPair pair = yearPair(request);
    List<Map<String, Object>> planned =
        castMap(teacherMigrationPreview(request).data()).get("planned") instanceof List<?> list
            ? list.stream().filter(Map.class::isInstance).map(x -> (Map<String, Object>) x).toList()
            : List.of();
    Integer historyId = insertHistory("teacher-assignments", request);
    List<Integer> created = new ArrayList<>();
    for (Map<String, Object> item : planned) {
      TeacherStandardSubject source =
          teacherAssignmentRepository.findAllByOrganization_Id(pair.organizationId()).stream()
              .filter(a -> Objects.equals(a.getId(), integer(item.get("source_id"))))
              .findFirst()
              .orElseThrow();
      TeacherStandardSubject copy = new TeacherStandardSubject();
      copy.setOrganization(source.getOrganization());
      copy.setUser(source.getUser());
      copy.setAcademicYear(
          academicYearService
              .findInOrganization(pair.targetYear(), pair.organizationId())
              .orElseThrow());
      copy.setStandard(
          item.get("standard_id") == null
              ? null
              : standardRepository
                  .findByIdAndOrganization_Id(
                      integer(item.get("standard_id")), pair.organizationId())
                  .orElseThrow());
      copy.setSubject(
          item.get("subject_id") == null
              ? null
              : subjectRepository
                  .findByIdAndOrganization_Id(
                      integer(item.get("subject_id")), pair.organizationId())
                  .orElseThrow());
      copy.setType(source.getType());
      copy.setClassTeacher(source.isClassTeacher());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      created.add(teacherAssignmentRepository.save(copy).getId());
    }
    Map<String, Object> report =
        Map.of("created", created.size(), "created_assignment_ids", created);
    finishHistory(historyId, "COMPLETED", report, null);
    return ApiResponseDto.success("Teacher assignments migrated successfully", report);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> fullYearMigration(Map<String, Object> request) {
    ApiResponseDto<Map<String, Object>> academic = executeAcademic(request);
    ApiResponseDto<Map<String, Object>> students = executeStudentYearMappings(request);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("academic", academic.data());
    result.put("students", students.data());
    return ApiResponseDto.success("Full academic year migration completed", result);
  }

  private YearPair yearPair(Map<String, Object> request) {
    Integer org = currentUserService.organizationId(),
        source = required(request, "source_academic_year_id"),
        target = required(request, "target_academic_year_id");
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
    Map<Integer, Integer> result = new HashMap<>();
    List<Standard> targets =
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, targetYear);
    for (Standard source :
        standardRepository.findAllByOrganization_IdAndAcademicYear_Id(org, sourceYear)) {
      Standard found =
          targets.stream()
              .filter(t -> classKey(t).equals(classKey(source)))
              .findFirst()
              .orElse(null);
      if (found == null && create) {
        found = copyStandard(source, targetYear, org);
        targets.add(found);
      }
      result.put(source.getId(), found == null ? null : found.getId());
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

  private Integer insertHistory(String type, Map<String, Object> params) {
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

  private Params params(Map<String, Object> request) {
    int org = currentUserService.organizationId();
    Integer sourceYear = required(request, "source_academic_year_id"),
        targetYear = required(request, "target_academic_year_id");
    Integer sourceStandard = required(request, "source_standard_id"),
        targetStandard = required(request, "target_standard_id");
    return new Params(org, sourceYear, targetYear, sourceStandard, targetStandard);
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

  private Standard copyStandard(Standard source, Integer targetYear, Integer org) {
    Standard copy = new Standard();
    copy.setOrganization(source.getOrganization());
    copy.setAcademicYear(academicYearService.findInOrganization(targetYear, org).orElseThrow());
    copy.setClassName(source.getClassName());
    copy.setSection(source.getSection());
    copy.setStream(source.getStream());
    copy.setRoomName(source.getRoomName());
    return standardRepository.save(copy);
  }

  private String classKey(Standard s) {
    return (s.getClassName() + "|" + s.getSection() + "|" + s.getStream()).toLowerCase(Locale.ROOT);
  }

  private com.ellifo.backend.entity.Student jdbcStudent(Integer id, Integer org) {
    return studentRepository
        .findByIdAndOrganization_Id(id, org)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
  }

  private Integer required(Map<String, Object> map, String key) {
    Integer value = integer(map.get(key));
    if (value == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " is required");
    return value;
  }

  private Integer integer(Object value) {
    if (value instanceof Number n) return n.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (Exception ex) {
      return null;
    }
  }

  private List<Integer> intList(Object raw) {
    if (!(raw instanceof List<?> list)) return List.of();
    return list.stream().map(this::integer).filter(Objects::nonNull).distinct().toList();
  }

  private Map<String, Object> castMap(Map<?, ?> map) {
    Map<String, Object> result = new LinkedHashMap<>();
    map.forEach((k, v) -> result.put(String.valueOf(k), v));
    return result;
  }

  private String join(Object... values) {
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
