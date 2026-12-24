package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SyllabusMappingListQueryDto;
import com.ellifo.backend.dto.SyllabusDependenciesQueryDto;
import com.ellifo.backend.dto.SyllabusUploadBlockQueryDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.PermissionEvaluator;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class SyllabusManagementService {
  private final SyllabusRepository syllabi;
  private final SyllabusItemRepository items;
  private final SyllabusContentBlockRepository blocks;
  private final SyllabusMappingRepository mappings;
  private final SyllabusClassCourseRepository classCourses;
  private final SyllabusUnlockRepository unlocks;
  private final SyllabusMappingOverrideRepository overrides;
  private final SyllabusContentReferenceRepository contentReferences;
  private final SyllabusMappingPositionRepository positions;
  private final AcademicYearRepository years;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final StudentRepository students;
  private final StudentStandardRepository studentStandards;
  private final TeacherStandardSubjectRepository teacherAssignments;
  private final PermissionEvaluator permissionEvaluator;
  private final CurrentUserService current;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> viewerMappings() {
    List<SyllabusMapping> rows = mappings.findAllByOrganizationIdAndAcademicYearId(
        current.organizationId(), current.academicYearId()).stream()
        .filter(this::canViewMapping).toList();
    return ApiResponseDto.success(
        mappingViews(rows));
  }

  public ApiResponseDto<?> youtube(String url, String videoId) {
    String raw = Objects.requireNonNullElse(url, Objects.requireNonNullElse(videoId, ""));
    String id = raw.replaceAll(".*(?:v=|youtu\\.be/|shorts/)", "").split("[?&#]", 2)[0].trim();
    if (!id.matches("[A-Za-z0-9_-]{11}"))
      throw new IllegalArgumentException("Valid YouTube URL or video_id is required");
    Map<?, ?> data =
        org.springframework.web.client.RestClient.create()
            .get()
            .uri(
                "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v="
                    + id
                    + "&format=json")
            .retrieve()
            .body(Map.class);
    return ApiResponseDto.success(
        Map.of(
            "video_id",
            id,
            "title",
            Objects.toString(data.get("title"), ""),
            "thumbnail_url",
            Objects.toString(data.get("thumbnail_url"), "")));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> record(Integer id, String kind, Integer recordId) {
    requireSyllabus(id);
    if ("items".equals(kind)) {
      SyllabusItem item = requireSyllabusItem(id, recordId);
      return ApiResponseDto.success(
          Map.of(
              "item",
              itemView(item),
              "blocks",
              blocks.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id).stream()
                  .filter(x -> x.getItemId().equals(recordId))
                  .sorted(Comparator.comparing(SyllabusContentBlock::getSortOrder))
                  .map(this::blockView)
                  .toList()));
    }
    if ("blocks".equals(kind))
      return ApiResponseDto.success(Map.of("block", blockView(block(id, recordId))));
    throw new IllegalArgumentException("Record not found");
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> dependencies(Integer id, SyllabusDependenciesQueryDto query) {
    String type = requireDependencyTarget(id, query);
    List<SyllabusMapping> applicable = dependencyMappings(id, query.getMappingId());
    List<Integer> mappingIds = applicable.stream().map(SyllabusMapping::getId).toList();
    Map<Integer, List<SyllabusContentReference>> referencesByMapping = contentReferences
        .findAllByOrganizationIdAndMappingIdIn(current.organizationId(), mappingIds)
        .stream()
        .filter(reference -> "ITEM".equals(type)
            ? Objects.equals(reference.getItemId(), query.getEntityId())
            : Objects.equals(reference.getBlockId(), query.getEntityId()))
        .collect(java.util.stream.Collectors.groupingBy(SyllabusContentReference::getMappingId));
    List<Map<String, Object>> summaries = mappingViews(applicable);
    List<Map<String, Object>> referenced = new ArrayList<>();
    for (int index = 0; index < applicable.size(); index++) {
      SyllabusMapping m = applicable.get(index);
      List<SyllabusContentReference> refs = referencesByMapping.getOrDefault(m.getId(), List.of());
      if (!refs.isEmpty()) {
        Map<String, Object> summary = summaries.get(index);
        summary.put("reference_count", refs.size());
        referenced.add(summary);
      }
    }
    return dependencyResponse(query, applicable, referenced);
  }

  private String requireDependencyTarget(Integer syllabusId, SyllabusDependenciesQueryDto query) {
    requireSyllabus(syllabusId);
    String type = Objects.requireNonNullElse(query.getEntityType(), "ITEM").toUpperCase(Locale.ROOT);
    Integer entityId = query.getEntityId();
    if (entityId == null || !Set.of("ITEM", "BLOCK").contains(type))
      throw new IllegalArgumentException("entity_type and entity_id are required");
    if ("ITEM".equals(type)) requireSyllabusItem(syllabusId, entityId);
    else block(syllabusId, entityId);
    return type;
  }

  private List<SyllabusMapping> dependencyMappings(Integer syllabusId, Integer mappingId) {
    return mappingId == null
        ? mappings.findAllByOrganizationIdAndSyllabusId(current.organizationId(), syllabusId)
        : List.of(mapping(mappingId));
  }

  private ApiResponseDto<?> dependencyResponse(
      SyllabusDependenciesQueryDto query,
      List<SyllabusMapping> applicable,
      List<Map<String, Object>> referenced) {
    String action = Objects.requireNonNullElse(query.getAction(), "EDIT").toUpperCase(Locale.ROOT);
    return ApiResponseDto.success(
        Map.of(
            "action",
            action,
            "context",
            query.getMappingId() == null ? "LIBRARY" : "MAPPING",
            "strategy",
            referenced.isEmpty() ? "IN_PLACE" : "MAPPING_COPY",
            "reference_count",
            referenced.stream().mapToInt(x -> ((Number) x.get("reference_count")).intValue()).sum(),
            "referenced_by",
            referenced,
            "used_by",
            applicable.stream().map(this::mappingView).toList(),
            "message",
            referenced.isEmpty()
                ? "No lesson plans reference this record."
                : "Lesson plans reference this record; saving a class change should create a"
                    + " separate copy."));
  }

  @Transactional
  public ApiResponseDto<?> reorderItems(Integer id, com.ellifo.backend.dto.SyllabusRequestDto b) {
    requireSyllabus(id);
    List<Integer> ids = b.getOrderedIds();
    Set<Integer> orderedIds = new HashSet<>(ids);
    List<SyllabusItem> all =
        items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id);
    Map<Integer, SyllabusItem> itemsById = all.stream()
        .collect(java.util.stream.Collectors.toMap(SyllabusItem::getId, item -> item));
    int order = 0;
    for (Integer itemId : ids) {
      SyllabusItem item = itemsById.get(itemId);
      if (item == null) throw new IllegalArgumentException("Syllabus item not found");
      item.setSortOrder(order++);
    }
    items.saveAll(all.stream().filter(item -> orderedIds.contains(item.getId())).toList());
    return ApiResponseDto.success("Items reordered", null);
  }

  @Transactional
  public ApiResponseDto<?> moveItem(Integer id, Integer itemId, com.ellifo.backend.dto.SyllabusRequestDto b) {
    SyllabusItem item = requireSyllabusItem(id, itemId);
    requireConcurrencyStamp(item.getConcurrencyStamp(), b.getConcurrencyStamp());
    Integer parent = b.getParentId();
    validateLibraryHierarchy(id, item.getItemType(), parent);
    item.setParentId(parent);
    if (b.getSortOrder() != null) item.setSortOrder(b.getSortOrder());
    item.setConcurrencyStamp(item.getConcurrencyStamp() + 1);
    items.save(item);
    return ApiResponseDto.success("Item moved", itemView(item));
  }

  @Transactional
  public ApiResponseDto<?> setLock(Integer id, Integer itemId, com.ellifo.backend.dto.SyllabusRequestDto b) {
    requireSyllabusItem(id, itemId);
    Integer mappingId = b.getMappingId();
    mapping(mappingId);
    boolean locked = !Boolean.FALSE.equals(b.getLocked());
    Optional<SyllabusUnlock> row =
        unlocks.findByOrganizationIdAndMappingIdAndItemId(
            current.organizationId(), mappingId, itemId);
    if (locked) row.ifPresent(unlocks::delete);
    else if (row.isEmpty()) {
      SyllabusUnlock unlock = new SyllabusUnlock();
      unlock.setOrganizationId(current.organizationId());
      unlock.setMappingId(mappingId);
      unlock.setItemId(itemId);
      unlock.setCreatedBy(current.userId());
      unlocks.save(unlock);
    }
    return ApiResponseDto.success("Item lock updated", Map.of("locked", locked));
  }

  @Transactional
  public ApiResponseDto<?> reorderBlocks(Integer id, com.ellifo.backend.dto.SyllabusRequestDto b) {
    requireSyllabus(id);
    List<Integer> ids = b.getOrderedIds();
    Set<Integer> orderedIds = new HashSet<>(ids);
    List<SyllabusContentBlock> all =
        blocks.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id);
    Map<Integer, SyllabusContentBlock> blocksById = all.stream()
        .collect(java.util.stream.Collectors.toMap(SyllabusContentBlock::getId, block -> block));
    int order = 0;
    for (Integer blockId : ids) {
      SyllabusContentBlock block = blocksById.get(blockId);
      if (block == null) throw new IllegalArgumentException("Content block not found");
      block.setSortOrder(order++);
    }
    blocks.saveAll(all.stream().filter(block -> orderedIds.contains(block.getId())).toList());
    return ApiResponseDto.success("Blocks reordered", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> mappings(SyllabusMappingListQueryDto q) {
    Integer year = q.getAcademicYearId();
    List<SyllabusMapping> rows =
        mappings.findAllByOrganizationIdAndAcademicYearId(current.organizationId(), year);
    if (q.getSyllabusId() != null)
      rows =
          rows.stream()
              .filter(m -> m.getSyllabusId().equals(q.getSyllabusId()))
              .toList();
    if (q.getStatus() != null)
      rows = rows.stream().filter(m -> m.getStatus().equalsIgnoreCase(q.getStatus())).toList();
    int total = rows.size(),
        page = q.getPage() == null ? 1 : q.getPage(),
        limit = q.getLimit() == null ? 50 : q.getLimit();
    int from = Math.min((page - 1) * limit, total), to = Math.min(from + limit, total);
    return ApiResponseDto.success(rows.subList(from, to).stream().map(this::mappingView).toList())
        .withExtra(
            "pagination",
            Map.of(
                "total",
                total,
                "page",
                page,
                "limit",
                limit,
                "totalPages",
                (int) Math.ceil((double) total / limit)));
  }

  @Transactional
  public ApiResponseDto<?> createMapping(com.ellifo.backend.dto.SyllabusRequestDto b) {
    int sid = b.getSyllabusId();
    Syllabus syl = requireSyllabus(sid);
    int year = b.getAcademicYearId();
    List<com.ellifo.backend.dto.SyllabusRequestDto.MappingAssignment> assignments =
        b.getAssignments() == null ? List.of() : b.getAssignments();
    List<Integer> standardIds = assignments.stream()
        .map(com.ellifo.backend.dto.SyllabusRequestDto.MappingAssignment::getStandardId)
        .distinct().toList();
    List<Integer> subjectIds = assignments.stream()
        .map(com.ellifo.backend.dto.SyllabusRequestDto.MappingAssignment::getSubjectId)
        .distinct().toList();
    Set<Integer> availableStandardIds = standards
        .findAllByOrganization_IdAndIdIn(current.organizationId(), standardIds).stream()
        .map(Standard::getId).collect(java.util.stream.Collectors.toSet());
    Set<Integer> availableSubjectIds = subjects
        .findAllByOrganization_IdAndIdIn(current.organizationId(), subjectIds).stream()
        .map(Subject::getId).collect(java.util.stream.Collectors.toSet());
    List<SyllabusMapping> pendingMappings = new ArrayList<>();
    for (var assignment : assignments) {
      int standard = assignment.getStandardId(), subject = assignment.getSubjectId();
      if (!availableStandardIds.contains(standard)) throw new IllegalArgumentException("Standard not found");
      if (!availableSubjectIds.contains(subject)) throw new IllegalArgumentException("Subject not found");
      SyllabusMapping m = new SyllabusMapping();
      m.setOrganizationId(current.organizationId());
      m.setSyllabusId(syl.getId());
      m.setAcademicYearId(year);
      m.setStandardId(standard);
      m.setSubjectId(subject);
      m.setNotes(java.util.Objects.toString(b.getNotes(), null));
      m.setStatus("ACTIVE");
      m.setCreatedBy(current.userId());
      pendingMappings.add(m);
    }
    List<Map<String, Object>> created = mappings.saveAll(pendingMappings).stream()
        .map(this::mappingView).toList();
    return ApiResponseDto.success("Syllabus mappings created", Map.of("mappings", created));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> getMapping(Integer id) {
    return ApiResponseDto.success(mappingView(mapping(id)));
  }

  @Transactional
  public ApiResponseDto<?> updateMapping(Integer id, com.ellifo.backend.dto.SyllabusRequestDto b) {
    SyllabusMapping m = mapping(id);
    if (b.getStatus() != null) m.setStatus(java.util.Objects.toString(b.getStatus(), null));
    if (b.getNotes() != null) m.setNotes(b.getNotes());
    m.setUpdatedBy(current.userId());
    mappings.save(m);
    return ApiResponseDto.success("Syllabus mapping updated", mappingView(m));
  }

  @Transactional
  public ApiResponseDto<?> retireMapping(Integer id, boolean confirm) {
    SyllabusMapping m = mapping(id);
    if ("RETIRED".equalsIgnoreCase(m.getStatus()))
      return ApiResponseDto.success("Syllabus mapping retired", mappingView(m));
    List<SyllabusContentReference> refs =
        contentReferences.findAllByOrganizationIdAndMappingId(current.organizationId(), id);
    long historical = refs.stream().filter(SyllabusContentReference::isHistorical).count();
    if (!refs.isEmpty() && !confirm) {
      throw new com.ellifo.backend.exception.ApiContractException(
          org.springframework.http.HttpStatus.CONFLICT,
          "CONFIRMATION_REQUIRED",
          refs.size() + " lesson plan link(s) use this class's syllabus. They are kept and stay readable, but the class will no longer show this syllabus. Confirm to retire.",
          Map.of("reference_count", refs.size(), "historical_reference_count", historical));
    }
    m.setStatus("RETIRED");
    m.setActiveSlot(null);
    m.setRetiredAt(java.time.Instant.now());
    m.setRetiredBy(current.userId());
    m.setUpdatedBy(current.userId());
    mappings.save(m);
    Map<String, Object> response = new LinkedHashMap<>(mappingView(m));
    response.put("reference_count", refs.size());
    return ApiResponseDto.success("Syllabus mapping retired", response);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> mappingOptions(Integer academicYearId) {
    Integer organizationId = current.organizationId();
    AcademicYear year = years.findByIdAndOrganization_Id(academicYearId, organizationId)
        .orElseThrow(() -> new IllegalArgumentException("Academic year not found"));
    List<Standard> classRows = standards.findAllByOrganization_IdAndAcademicYear_Id(
        organizationId, academicYearId);
    List<Subject> subjectRows = subjects.findAllByOrganization_IdAndAcademicYear_Id(
        organizationId, academicYearId);
    List<SyllabusClassCourse> courseRows = classCourses.findAllByOrganizationIdAndAcademicYearId(
        organizationId, academicYearId);
    List<SyllabusMapping> liveMappings = mappings.findAllByOrganizationIdAndAcademicYearId(
        organizationId, academicYearId).stream()
        .filter(m -> Objects.equals(m.getActiveSlot(), 1))
        .toList();
    Map<Integer, Syllabus> syllabusById = liveMappings.isEmpty() ? Map.of()
        : syllabi.findAllByOrganizationIdAndIdIn(organizationId,
            liveMappings.stream().map(SyllabusMapping::getSyllabusId).distinct().toList())
            .stream().collect(java.util.stream.Collectors.toMap(Syllabus::getId, s -> s));
    List<Map<String, Object>> classOptions = classRows.stream().map(s -> {
      Map<String, Object> standard = new LinkedHashMap<>();
      standard.put("id", s.getId());
      standard.put("class_name", s.getClassName());
      standard.put("section", s.getSection());
      standard.put("stream", s.getStream());
      List<Map<String, Object>> coursesForClass = courseRows.stream()
          .filter(c -> Objects.equals(c.getStandardId(), s.getId()))
          .map(c -> Map.<String, Object>of("id", c.getId(), "course_name", c.getCourseName()))
          .toList();
      List<Map<String, Object>> subjectsForClass = subjectRows.stream()
          .filter(sub -> sub.getStandard() == null || Objects.equals(sub.getStandard().getId(), s.getId()))
          .map(sub -> {
            Map<String, Object> subject = new LinkedHashMap<>();
            subject.put("id", sub.getId());
            subject.put("name", sub.getName());
            subject.put("code", sub.getCode());
            subject.put("mappings", liveMappings.stream()
                .filter(m -> Objects.equals(m.getStandardId(), s.getId())
                    && Objects.equals(m.getSubjectId(), sub.getId()))
                .map(m -> {
                  Syllabus syllabus = syllabusById.get(m.getSyllabusId());
                  Map<String, Object> mapping = new LinkedHashMap<>();
                  mapping.put("id", m.getId());
                  mapping.put("status", m.getStatus());
                  mapping.put("syllabus_id", m.getSyllabusId());
                  mapping.put("syllabus_title", syllabus == null ? null : syllabus.getTitle());
                  mapping.put("course_name", syllabus == null ? null : syllabus.getClassName());
                  mapping.put("subject_name", syllabus == null ? null : syllabus.getSubjectName());
                  return mapping;
                }).toList());
            return subject;
          }).toList();
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("standard", standard);
      row.put("courses", coursesForClass);
      row.put("subjects", subjectsForClass);
      return row;
    }).toList();
    return ApiResponseDto.success(Map.of(
        "academic_year", Map.of("id", year.getId(), "name", year.getName()),
        "classes", classOptions));
  }

  @Transactional
  public ApiResponseDto<?> addCourse(com.ellifo.backend.dto.SyllabusRequestDto b) {
    int standard = b.getStandardId();
    String name = b.getCourseName();
    int year = b.getAcademicYearId();
    SyllabusClassCourse c = new SyllabusClassCourse();
    c.setOrganizationId(current.organizationId());
    c.setAcademicYearId(year);
    c.setStandardId(standard);
    c.setCourseName(name);
    c.setCreatedBy(current.userId());
    classCourses.save(c);
    return ApiResponseDto.success(
        "Course added", Map.of("id", c.getId(), "standard_id", standard, "course_name", name));
  }

  @Transactional
  public ApiResponseDto<?> removeCourse(Integer id) {
    SyllabusClassCourse c =
        classCourses
            .findById(id)
            .filter(x -> x.getOrganizationId().equals(current.organizationId()))
            .orElseThrow(() -> new IllegalArgumentException("Course link not found"));
    classCourses.delete(c);
    return ApiResponseDto.success("Course removed", null);
  }

  @Transactional
  public ApiResponseDto<?> renameCourse(com.ellifo.backend.dto.SyllabusRequestDto b) {
    String from = b.getFromCourseName(), to = b.getToCourseName();
    List<SyllabusClassCourse> rows =
        classCourses.findAllByOrganizationIdAndAcademicYearId(
            current.organizationId(),
            current.academicYearId());
    int count = 0;
    for (SyllabusClassCourse c : rows)
      if (c.getCourseName().equalsIgnoreCase(from)) {
        c.setCourseName(to);
        classCourses.save(c);
        count++;
      }
    return ApiResponseDto.success("Course renamed", Map.of("updated", count));
  }

  @Transactional
  public ApiResponseDto<?> carryForward(com.ellifo.backend.dto.SyllabusRequestDto b, boolean commit) {
    int source = b.getSourceAcademicYearId(), target = b.getTargetAcademicYearId();
    if (source == target) throw new IllegalArgumentException("Choose two different academic years");
    AcademicYear sourceYear =
        years
            .findByIdAndOrganization_Id(source, current.organizationId())
            .orElseThrow(() -> new IllegalArgumentException("Academic year not found"));
    AcademicYear targetYear =
        years
            .findByIdAndOrganization_Id(target, current.organizationId())
            .orElseThrow(() -> new IllegalArgumentException("Academic year not found"));
    List<SyllabusMapping> old =
        mappings.findAllByOrganizationIdAndAcademicYearId(current.organizationId(), source);
    if (b.getSyllabusId() != null)
      old =
          old.stream().filter(m -> m.getSyllabusId().equals(b.getSyllabusId())).toList();
    if (b.getMappingIds() != null) {
      Set<Integer> ids = new java.util.HashSet<>(b.getMappingIds());
      old = old.stream().filter(m -> ids.contains(m.getId())).toList();
    }
    List<Map<String, Object>> preview = buildCarryForwardPreview(old, target);
    Map<String, Object> yearData = carryForwardYearData(sourceYear, targetYear, preview);
    if (!commit) return ApiResponseDto.success(yearData);
    return ApiResponseDto.success(commitCarryForward(b, target, yearData, preview));
  }

  /** Resolves matching classes and subjects and reports blocked rows before any writes occur. */
  private List<Map<String, Object>> buildCarryForwardPreview(List<SyllabusMapping> old, Integer targetYearId) {
    Integer organizationId = current.organizationId();
    Set<Integer> sourceStandardIds = old.stream().map(SyllabusMapping::getStandardId).collect(java.util.stream.Collectors.toSet());
    Set<Integer> sourceSubjectIds = old.stream().map(SyllabusMapping::getSubjectId).collect(java.util.stream.Collectors.toSet());
    CarryForwardLookup lookup = new CarryForwardLookup(
        standards.findAllByOrganization_IdAndIdIn(organizationId, sourceStandardIds).stream()
            .collect(java.util.stream.Collectors.toMap(Standard::getId, standard -> standard)),
        subjects.findAllByOrganization_IdAndIdIn(organizationId, sourceSubjectIds).stream()
            .collect(java.util.stream.Collectors.toMap(Subject::getId, subject -> subject)),
        standards.findAllByOrganization_IdAndAcademicYear_Id(organizationId, targetYearId),
        subjects.findAllByOrganization_IdAndAcademicYear_Id(organizationId, targetYearId));
    List<Map<String, Object>> preview = new ArrayList<>();
    for (SyllabusMapping mapping : old) preview.add(carryForwardPreviewRow(mapping, lookup));
    return preview;
  }

  private Map<String, Object> carryForwardPreviewRow(
      SyllabusMapping mapping, CarryForwardLookup lookup) {
    Standard sourceStandard = lookup.sourceStandards().get(mapping.getStandardId());
    Subject sourceSubject = lookup.sourceSubjects().get(mapping.getSubjectId());
    Standard targetStandard = matchingTargetStandard(sourceStandard, lookup.targetStandards());
    Subject targetSubject =
        matchingTargetSubject(sourceSubject, targetStandard, lookup.targetSubjects());
    boolean ready = targetStandard != null && targetSubject != null;
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("source_mapping", mappingView(mapping));
    row.put("target_standard", targetStandardView(targetStandard));
    row.put("target_subject", targetSubjectView(targetSubject));
    row.put("existing_mapping_id", null);
    row.put("status", ready ? "READY" : "BLOCKED");
    row.put("issues", carryForwardIssues(ready));
    return row;
  }

  private Standard matchingTargetStandard(Standard source, List<Standard> targetStandards) {
    if (source == null) return null;
    return targetStandards.stream()
        .filter(target ->
            Objects.equals(target.getClassName(), source.getClassName())
                && Objects.equals(target.getSection(), source.getSection())
                && Objects.equals(target.getStream(), source.getStream()))
        .findFirst()
        .orElse(null);
  }

  private Subject matchingTargetSubject(
      Subject source, Standard targetStandard, List<Subject> targetSubjects) {
    if (source == null || targetStandard == null) return null;
    return targetSubjects.stream()
        .filter(
            subject ->
                subject.getStandard() != null
                    && targetStandard.getId().equals(subject.getStandard().getId()))
        .filter(subject -> subject.getName().equalsIgnoreCase(source.getName()))
        .findFirst()
        .orElse(null);
  }

  private Map<String, Object> targetStandardView(Standard target) {
    return target == null
        ? null
        : Map.of(
            "id", target.getId(),
            "class_name", Objects.toString(target.getClassName(), ""),
            "section", Objects.toString(target.getSection(), ""),
            "stream", Objects.toString(target.getStream(), ""));
  }

  private Map<String, Object> targetSubjectView(Subject target) {
    return target == null ? null : Map.of("id", target.getId(), "name", target.getName());
  }

  private List<Map<String, Object>> carryForwardIssues(boolean ready) {
    return ready
        ? List.of()
        : List.of(
            Map.of(
                "code", "TARGET_CLASS_OR_SUBJECT_NOT_FOUND",
                "message", "Matching class and subject were not found in target academic year"));
  }

  private record CarryForwardLookup(
      Map<Integer, Standard> sourceStandards,
      Map<Integer, Subject> sourceSubjects,
      List<Standard> targetStandards,
      List<Subject> targetSubjects) {}

  private Map<String, Object> carryForwardYearData(
      AcademicYear sourceYear, AcademicYear targetYear, List<Map<String, Object>> preview) {
    return Map.of(
            "source_academic_year",
            Map.of("id", sourceYear.getId(), "name", sourceYear.getName()),
            "target_academic_year",
            Map.of("id", targetYear.getId(), "name", targetYear.getName()),
            "rows",
            preview);
  }

  /** Writes only a fully valid preview, skipping mappings already present in the target year. */
  private Map<String, Object> commitCarryForward(
      com.ellifo.backend.dto.SyllabusRequestDto request,
      Integer targetYearId,
      Map<String, Object> yearData,
      List<Map<String, Object>> preview) {
    CarryForwardPlan plan = prepareCarryForward(targetYearId, preview);
    List<SyllabusMapping> savedMappings = mappings.saveAll(plan.pendingMappings());
    List<MappingCopyReference> copyReferences = new ArrayList<>();
    for (int index = 0; index < savedMappings.size(); index++) {
      SyllabusMapping saved = savedMappings.get(index);
      Integer sourceId = plan.sourceMappingIds().get(index);
      copyReferences.add(new MappingCopyReference(sourceId, saved.getId()));
      plan.created().add(Map.of("source_mapping_id", sourceId, "mapping_id", saved.getId()));
    }
    if (!Boolean.FALSE.equals(request.getCarryCustomizations())) copyCustomizationsBatch(copyReferences);
    return carryForwardResult(yearData, plan.created(), plan.skipped());
  }

  private CarryForwardPlan prepareCarryForward(Integer targetYearId, List<Map<String, Object>> preview) {
    List<Map<String, Object>> created = new ArrayList<>(), skipped = new ArrayList<>();
    List<SyllabusMapping> targetMappings = mappings.findAllByOrganizationIdAndAcademicYearId(
        current.organizationId(), targetYearId);
    Set<String> existingTargets = targetMappings.stream().map(this::syllabusMappingKey)
        .collect(java.util.stream.Collectors.toSet());
    List<SyllabusMapping> pendingMappings = new ArrayList<>();
    List<Integer> sourceMappingIds = new ArrayList<>();
    for (Map<String, Object> row : preview) {
      if (!"READY".equals(row.get("status")))
        throw new IllegalArgumentException("Some selected assignments cannot be carried forward");
      Map<?, ?> src = (Map<?, ?>) row.get("source_mapping"),
          dst = (Map<?, ?>) row.get("target_standard"),
          sub = (Map<?, ?>) row.get("target_subject");
      Integer syllabusId = number(src.get("syllabus_id"));
      Integer standardId = number(dst.get("id"));
      Integer subjectId = number(sub.get("id"));
      String targetKey = syllabusMappingKey(syllabusId, standardId, subjectId);
      if (!existingTargets.add(targetKey)) {
        skipped.add(Map.of("source_mapping_id", src.get("id")));
        continue;
      }
      SyllabusMapping n = new SyllabusMapping();
      n.setOrganizationId(current.organizationId());
      n.setAcademicYearId(targetYearId);
      n.setSyllabusId(syllabusId);
      n.setStandardId(standardId);
      n.setSubjectId(subjectId);
      n.setStatus("ACTIVE");
      n.setCarriedFromMappingId(number(src.get("id")));
      n.setNotes(java.util.Objects.toString(src.get("notes"), null));
      n.setCreatedBy(current.userId());
      pendingMappings.add(n);
      sourceMappingIds.add(number(src.get("id")));
    }
    return new CarryForwardPlan(pendingMappings, sourceMappingIds, created, skipped);
  }

  private Map<String, Object> carryForwardResult(
      Map<String, Object> yearData,
      List<Map<String, Object>> created,
      List<Map<String, Object>> skipped) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("source_academic_year", yearData.get("source_academic_year"));
    result.put("target_academic_year", yearData.get("target_academic_year"));
    result.put("created", created);
    result.put("skipped", skipped);
    return result;
  }

  private record CarryForwardPlan(
      List<SyllabusMapping> pendingMappings,
      List<Integer> sourceMappingIds,
      List<Map<String, Object>> created,
      List<Map<String, Object>> skipped) {}

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(
      String search, String status, String className, int requestedPage, int requestedLimit) {
    int page = Math.max(requestedPage, 1);
    int limit = Math.min(Math.max(requestedLimit, 1), 100);
    String normalizedStatus = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
    String normalizedClass = className == null ? "" : className.trim();
    String normalizedSearch = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

    List<Syllabus> matching = syllabi.findAllByOrganizationId(current.organizationId()).stream()
        .filter(s -> !normalizedStatus.equals("ACTIVE") && !normalizedStatus.equals("ARCHIVED")
            || normalizedStatus.equalsIgnoreCase(s.getStatus()))
        .filter(s -> normalizedClass.isEmpty() || normalizedClass.equals(s.getClassName()))
        .filter(s -> normalizedSearch.isEmpty()
            || containsIgnoreCase(s.getTitle(), normalizedSearch)
            || containsIgnoreCase(s.getSubjectName(), normalizedSearch)
            || containsIgnoreCase(s.getClassName(), normalizedSearch)
            || containsIgnoreCase(s.getBoard(), normalizedSearch))
        .sorted(Comparator.comparing(Syllabus::getUpdatedAt,
                Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Syllabus::getId, Comparator.reverseOrder()))
        .toList();
    int offset = Math.min((page - 1) * limit, matching.size());
    List<Map<String, Object>> rows = matching.stream().skip(offset).limit(limit)
        .map(this::toSyllabusResponse).toList();
    return ApiResponseDto.success(rows).withExtra("pagination", Map.of(
        "page", page, "limit", limit, "total", matching.size(),
        "total_pages", (int) Math.ceil((double) matching.size() / limit)));
  }

  private boolean containsIgnoreCase(String value, String search) {
    return value != null && value.toLowerCase(Locale.ROOT).contains(search);
  }

  @Transactional
  public ApiResponseDto<?> create(com.ellifo.backend.dto.SyllabusRequestDto b) {
    Syllabus s = new Syllabus();
    s.setOrganizationId(current.organizationId());
    s.setCreatedBy(current.userId());
    applySyllabusRequest(s, b);
    syllabi.save(s);
    return ApiResponseDto.success("Syllabus created", toSyllabusResponse(s));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(toSyllabusResponse(requireSyllabus(id)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, com.ellifo.backend.dto.SyllabusRequestDto b) {
    Syllabus s = requireSyllabus(id);
    requireConcurrencyStamp(s.getConcurrencyStamp(), b.getConcurrencyStamp());
    applySyllabusRequest(s, b);
    s.setUpdatedBy(current.userId());
    s.setConcurrencyStamp(s.getConcurrencyStamp() + 1);
    syllabi.save(s);
    return ApiResponseDto.success("Syllabus updated", toSyllabusResponse(s));
  }

  @Transactional
  public ApiResponseDto<?> archive(Integer id, boolean archive) {
    Syllabus s = requireSyllabus(id);
    s.setStatus(archive ? "ARCHIVED" : "ACTIVE");
    s.setUpdatedBy(current.userId());
    s.setConcurrencyStamp(s.getConcurrencyStamp() + 1);
    syllabi.save(s);
    return ApiResponseDto.success(archive ? "Syllabus archived" : "Syllabus restored", toSyllabusResponse(s));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> tree(Integer id, Integer mappingId) {
    Syllabus s = requireSyllabus(id);
    SyllabusMapping mapping = mappingId == null ? null : mapping(mappingId);
    if (mapping != null) {
      if (!mapping.getSyllabusId().equals(id) || !canViewMapping(mapping))
        throw new org.springframework.security.access.AccessDeniedException(
            "You cannot view this class syllabus");
    } else if (!canViewLibrary())
      throw new org.springframework.security.access.AccessDeniedException(
          "A class mapping is required to view this syllabus");
    List<SyllabusItem> active = visibleItems(id, mapping).stream()
        .filter(i -> "ACTIVE".equals(i.getStatus()))
        .sorted(Comparator.comparing(SyllabusItem::getSortOrder)
            .thenComparing(SyllabusItem::getId))
        .toList();
    Map<Integer, List<SyllabusItem>> children = active.stream()
        .filter(i -> i.getParentId() != null)
        .collect(java.util.stream.Collectors.groupingBy(SyllabusItem::getParentId,
            LinkedHashMap::new, java.util.stream.Collectors.toList()));
    // The library editor starts at chapters. Older data may still have unit
    // roots, so expose their chapters as roots without mutating stored rows.
    List<SyllabusItem> roots = new ArrayList<>();
    for (SyllabusItem item : active) {
      if (item.getParentId() == null && "CHAPTER".equals(item.getItemType())) roots.add(item);
      if (item.getParentId() == null && "UNIT".equals(item.getItemType())) {
        roots.addAll(children.getOrDefault(item.getId(), List.of()).stream()
            .filter(child -> "CHAPTER".equals(child.getItemType())).toList());
      }
    }
    List<Map<String, Object>> its = roots.stream()
        .map(root -> nestedItemView(root, children)).toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("syllabus", toSyllabusResponse(s));
    data.put("context", mapping == null ? "LIBRARY" : "MAPPING");
    data.put("mapping", mapping == null ? null : mappingView(mapping));
    data.put("items", its);
    return ApiResponseDto.success(data);
  }

  private List<SyllabusItem> visibleItems(Integer syllabusId, SyllabusMapping mapping) {
    List<SyllabusItem> all = items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), syllabusId);
    if (mapping == null) return all.stream().filter(item -> item.getOriginMappingId() == null).toList();
    Map<Integer, SyllabusItem> visible = all.stream()
        .filter(item -> item.getOriginMappingId() == null
            || mapping.getId().equals(item.getOriginMappingId()))
        .collect(java.util.stream.Collectors.toMap(SyllabusItem::getId, item -> item));
    for (SyllabusMappingOverride override : overrides.findAllByOrganizationIdAndMappingId(
        current.organizationId(), mapping.getId())) {
      if (!"ITEM".equals(override.getEntityType())) continue;
      visible.remove(override.getSourceId());
      if (override.getReplacementId() != null) {
        all.stream().filter(item -> item.getId().equals(override.getReplacementId()))
            .findFirst().ifPresent(item -> visible.put(item.getId(), item));
      }
    }
    return new ArrayList<>(visible.values());
  }

  private Map<String, Object> nestedItemView(
      SyllabusItem item, Map<Integer, List<SyllabusItem>> children) {
    Map<String, Object> view = itemView(item);
    view.put("parent_id", null);
    view.put("children", children.getOrDefault(item.getId(), List.of()).stream()
        .filter(child -> "TOPIC".equals(child.getItemType()))
        .map(child -> {
          Map<String, Object> childView = itemView(child);
          childView.put("children", List.of());
          return childView;
        }).toList());
    return view;
  }

  private void validateLibraryHierarchy(Integer syllabusId, String itemType, Integer parentId) {
    String type = Objects.requireNonNullElse(itemType, "").toUpperCase(Locale.ROOT);
    if (parentId == null) {
      if (!"CHAPTER".equals(type))
        throw new IllegalArgumentException("Only chapters can be at the top level of the syllabus library");
      return;
    }
    SyllabusItem parent = requireSyllabusItem(syllabusId, parentId);
    if (!"CHAPTER".equals(parent.getItemType()) || !"TOPIC".equals(type))
      throw new IllegalArgumentException("Topics can be added inside chapters; chapters are the top level");
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> usage(Integer id) {
    requireSyllabus(id);
    Integer organizationId = current.organizationId();
    List<SyllabusMapping> syllabusMappings =
        mappings.findAllByOrganizationIdAndSyllabusId(organizationId, id);
    List<Integer> mappingIds = syllabusMappings.stream().map(SyllabusMapping::getId).toList();
    Map<Integer, Long> customizationCounts = overrides
        .findAllByOrganizationIdAndMappingIdIn(organizationId, mappingIds)
        .stream()
        .collect(java.util.stream.Collectors.groupingBy(
            SyllabusMappingOverride::getMappingId, java.util.stream.Collectors.counting()));
    Map<Integer, Long> referenceCounts = contentReferences
        .findAllByOrganizationIdAndMappingIdIn(organizationId, mappingIds)
        .stream()
        .collect(java.util.stream.Collectors.groupingBy(
            SyllabusContentReference::getMappingId, java.util.stream.Collectors.counting()));
    List<Map<String, Object>> data = mappingViews(syllabusMappings);
    for (int index = 0; index < syllabusMappings.size(); index++) {
      SyllabusMapping m = syllabusMappings.get(index);
      Map<String, Object> row = data.get(index);
      row.put("customization_count", customizationCounts.getOrDefault(m.getId(), 0L));
      row.put("reference_count", referenceCounts.getOrDefault(m.getId(), 0L));
    }
    return ApiResponseDto.success(data);
  }

  @Transactional
  public ApiResponseDto<?> addItem(Integer id, com.ellifo.backend.dto.SyllabusRequestDto b) {
    Syllabus s = requireSyllabus(id);
    SyllabusMapping mapping = b.getMappingId() == null ? null : mapping(b.getMappingId());
    if (mapping != null && !mapping.getSyllabusId().equals(id))
      throw new IllegalArgumentException("Syllabus mapping not found");
    SyllabusItem i = new SyllabusItem();
    i.setOrganizationId(current.organizationId());
    i.setSyllabusId(id);
    i.setCreatedBy(current.userId());
    i.setOriginMappingId(mapping == null ? null : mapping.getId());
    String itemType = b.getItemType() == null ? "CHAPTER" : b.getItemType().toUpperCase(Locale.ROOT);
    validateLibraryHierarchy(id, itemType, b.getParentId());
    i.setItemType(itemType);
    i.setTitle(b.getTitle());
    i.setParentId(b.getParentId());
    i.setDescription(java.util.Objects.toString(b.getDescription(), null));
    i.setLearningObjectives(java.util.Objects.toString(b.getLearningObjectives(), null));
    i.setLearningOutcomes(java.util.Objects.toString(b.getLearningOutcomes(), null));
    i.setEstimatedMinutes(b.getEstimatedMinutes());
    i.setSortOrder(
        b.getSortOrder() == null
            ? items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id).size()
            : b.getSortOrder());
    items.save(i);
    s.setConcurrencyStamp(s.getConcurrencyStamp() + 1);
    syllabi.save(s);
    return ApiResponseDto.success("Syllabus item created", itemView(i));
  }

  @Transactional
  public ApiResponseDto<?> editItem(Integer id, Integer itemId, com.ellifo.backend.dto.SyllabusRequestDto b) {
    SyllabusItem i = requireSyllabusItem(id, itemId);
    requireConcurrencyStamp(i.getConcurrencyStamp(), b.getConcurrencyStamp());
    SyllabusMapping mapping = b.getMappingId() == null ? null : mapping(b.getMappingId());
    if (mapping != null && !mapping.getSyllabusId().equals(id))
      throw new IllegalArgumentException("Syllabus mapping not found");
    if (mapping != null && !mapping.getId().equals(i.getOriginMappingId())) {
      SyllabusItem copy = new SyllabusItem();
      copy.setOrganizationId(i.getOrganizationId());
      copy.setSyllabusId(i.getSyllabusId());
      copy.setParentId(i.getParentId());
      copy.setItemType(i.getItemType());
      copy.setTitle(i.getTitle());
      copy.setDescription(i.getDescription());
      copy.setLearningObjectives(i.getLearningObjectives());
      copy.setLearningOutcomes(i.getLearningOutcomes());
      copy.setEstimatedMinutes(i.getEstimatedMinutes());
      copy.setSortOrder(i.getSortOrder());
      copy.setOriginMappingId(mapping.getId());
      copy.setSourceItemId(i.getId());
      copy.setCreatedBy(current.userId());
      applyItemChanges(copy, b);
      copy.setConcurrencyStamp(0);
      items.saveAndFlush(copy);
      SyllabusMappingOverride override = overrides
          .findByOrganizationIdAndMappingIdAndEntityTypeAndSourceId(
              current.organizationId(), mapping.getId(), "ITEM", i.getId())
          .orElseGet(SyllabusMappingOverride::new);
      override.setOrganizationId(current.organizationId());
      override.setMappingId(mapping.getId());
      override.setEntityType("ITEM");
      override.setSourceId(i.getId());
      override.setReplacementId(copy.getId());
      override.setReason("EDIT");
      override.setCreatedBy(current.userId());
      override.setUpdatedBy(current.userId());
      overrides.save(override);
      return ApiResponseDto.success("Syllabus item updated", Map.of(
          "item", itemView(copy), "strategy", "MAPPING_COPY", "isolated", true,
          "previous_id", i.getId()));
    }
    validateLibraryHierarchy(id, Objects.requireNonNullElse(b.getItemType(), i.getItemType()),
        b.getParentId() == null ? i.getParentId() : b.getParentId());
    applyItemChanges(i, b);
    i.setUpdatedBy(current.userId());
    i.setConcurrencyStamp(i.getConcurrencyStamp() + 1);
    items.save(i);
    return ApiResponseDto.success(
        "Syllabus item updated",
        Map.of("item", itemView(i), "strategy", "IN_PLACE", "isolated", false));
  }

  private void applyItemChanges(SyllabusItem item, com.ellifo.backend.dto.SyllabusRequestDto b) {
    if (b.getTitle() != null) item.setTitle(b.getTitle());
    if (b.getItemType() != null) item.setItemType(b.getItemType().toUpperCase(Locale.ROOT));
    if (b.getParentId() != null) item.setParentId(b.getParentId());
    if (b.getDescription() != null) item.setDescription(b.getDescription());
    if (b.getLearningObjectives() != null) item.setLearningObjectives(b.getLearningObjectives());
    if (b.getLearningOutcomes() != null) item.setLearningOutcomes(b.getLearningOutcomes());
    if (b.getSortOrder() != null) item.setSortOrder(b.getSortOrder());
    item.setUpdatedBy(current.userId());
  }

  @Transactional
  public ApiResponseDto<?> deleteItem(Integer id, Integer itemId) {
    SyllabusItem i = requireSyllabusItem(id, itemId);
    i.setStatus("RETIRED");
    i.setConcurrencyStamp(i.getConcurrencyStamp() + 1);
    items.save(i);
    return ApiResponseDto.success("Syllabus item retired", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> blocks(Integer id, Integer itemId, Integer mappingId) {
    requireSyllabusItem(id, itemId);
    if (mappingId != null && !canViewMapping(mapping(mappingId)))
      throw new org.springframework.security.access.AccessDeniedException(
          "You cannot view this class syllabus");
    if (mappingId == null && !canViewLibrary())
      throw new org.springframework.security.access.AccessDeniedException(
          "A class mapping is required to view this syllabus");
    return ApiResponseDto.success(
        Map.of(
            "blocks",
            blocks.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id).stream()
                .filter(b -> b.getItemId().equals(itemId) && "ACTIVE".equals(b.getStatus()))
                .sorted(Comparator.comparing(SyllabusContentBlock::getSortOrder))
                .map(this::blockView)
                .toList()));
  }

  @Transactional
  public ApiResponseDto<?> addBlock(Integer id, com.ellifo.backend.dto.SyllabusRequestDto b) {
    requireSyllabus(id);
    Integer itemId = b.getItemId();
    requireSyllabusItem(id, itemId);
    SyllabusContentBlock x = new SyllabusContentBlock();
    x.setOrganizationId(current.organizationId());
    x.setSyllabusId(id);
    x.setItemId(itemId);
    x.setBlockType(b.getBlockType() == null ? "TEXT" : b.getBlockType());
    x.setPurpose(b.getPurpose() == null ? "NOTES" : b.getPurpose());
    x.setTitle(java.util.Objects.toString(b.getTitle(), null));
    x.setBodyHtml(java.util.Objects.toString(b.getBodyHtml(), null));
    x.setDescription(java.util.Objects.toString(b.getDescription(), null));
    x.setUrl(java.util.Objects.toString(b.getUrl(), null));
    x.setEstimatedMinutes(b.getEstimatedMinutes());
    x.setSortOrder(b.getSortOrder() == null ? 0 : b.getSortOrder());
    x.setCreatedBy(current.userId());
    blocks.save(x);
    return ApiResponseDto.success("Content block created", Map.of("block", blockView(x)));
  }

  @Transactional
  public ApiResponseDto<?> uploadBlock(Integer id, MultipartFile file, SyllabusUploadBlockQueryDto q) {
    requireSyllabus(id);
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("No file uploaded");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("The file is larger than 25 MB");
    Integer itemId = q.getItemId();
    requireSyllabusItem(id, itemId);
    String name =
        UUID.randomUUID()
            + "-"
            + Path.of(Objects.requireNonNullElse(file.getOriginalFilename(), "attachment"))
                .getFileName();
    Path root =
        Path.of("uploads", "syllabi", String.valueOf(current.organizationId()))
            .toAbsolutePath()
            .normalize();
    try {
      Files.createDirectories(root);
      file.transferTo(root.resolve(name));
    } catch (IOException e) {
      throw new IllegalStateException("Upload failed", e);
    }
    SyllabusContentBlock b = new SyllabusContentBlock();
    b.setOrganizationId(current.organizationId());
    b.setSyllabusId(id);
    b.setItemId(itemId);
    b.setBlockType("ATTACHMENT");
    b.setPurpose(Objects.requireNonNullElse(q.getPurpose(), "NOTES"));
    b.setTitle(q.getTitle() == null ? file.getOriginalFilename() : q.getTitle());
    b.setDescription(q.getDescription());
    b.setFileKey(name);
    b.setFileName(file.getOriginalFilename());
    b.setFileType(file.getContentType());
    b.setFileSize((int) file.getSize());
    b.setCreatedBy(current.userId());
    blocks.save(b);
    return ApiResponseDto.success("Attachment uploaded", Map.of("block", blockView(b)));
  }

  public ResponseEntity<Resource> file(Integer id, Integer blockId, Integer mappingId) {
    SyllabusContentBlock b = block(id, blockId);
    if (mappingId != null && !canViewMapping(mapping(mappingId)))
      throw new org.springframework.security.access.AccessDeniedException(
          "You cannot view this class syllabus");
    if (mappingId == null && !canViewLibrary())
      throw new org.springframework.security.access.AccessDeniedException(
          "A class mapping is required to view this syllabus");
    if (b.getFileKey() == null) throw new IllegalArgumentException("File not found");
    Path
        root =
            Path.of("uploads", "syllabi", String.valueOf(current.organizationId()))
                .toAbsolutePath()
                .normalize(),
        path = root.resolve(b.getFileKey()).normalize();
    if (!path.startsWith(root) || !Files.isRegularFile(path))
      throw new IllegalArgumentException("File not found");
    return ResponseEntity.ok()
        .contentType(
            MediaType.parseMediaType(
                Objects.requireNonNullElse(b.getFileType(), "application/octet-stream")))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\""
                + Objects.requireNonNullElse(b.getFileName(), "file").replace("\"", "")
                + "\"")
        .body(new FileSystemResource(path));
  }

  @Transactional
  public ApiResponseDto<?> importOutline(Integer id, MultipartFile file) {
    requireSyllabus(id);
    if (file == null || file.isEmpty())
      throw new IllegalArgumentException("Choose an Excel or CSV file to import");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("The file is larger than 25 MB");
    String name = Objects.toString(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
    if (!name.matches(".*\\.(xlsx|xls|csv)$"))
      throw new IllegalArgumentException("Import an .xlsx, .xls or .csv file");
    List<List<String>> rows = readOutlineRows(file, name);
    if (rows.size() < 2)
      throw new IllegalArgumentException("The file has no rows below the header");
    if (rows.size() > 2001)
      throw new IllegalArgumentException("Import at most 2000 rows at a time");
    List<String> header = rows.get(0).stream().map(x -> x.toLowerCase(Locale.ROOT)).toList();
    int unit = column(header, "unit", "units"),
        chapter = column(header, "chapter", "chapters"),
        topic = column(header, "topic", "topics"),
        hours = column(header, "hours", "hour", "estimated hours", "duration (hours)"),
        description = column(header, "description", "details");
    if (unit < 0 && chapter < 0)
      throw new IllegalArgumentException(
          "The first row must name the columns: Unit, Chapter, Topic (and optionally Hours,"
              + " Description)");
    List<SyllabusItem> existing =
        items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id);
    int[] totals = importOutlineRows(id, rows, unit, chapter, topic, hours, description, existing);
    return ApiResponseDto.success(Map.of("created", totals[0], "reused", totals[1]));
  }

  /** Walks the hierarchy in file order so newly saved parents provide IDs to their children. */
  private int[] importOutlineRows(
      Integer syllabusId,
      List<List<String>> rows,
      int unitColumn,
      int chapterColumn,
      int topicColumn,
      int hoursColumn,
      int descriptionColumn,
      List<SyllabusItem> existing) {
    int created = 0;
    int reused = 0;
    for (int rowIndex = 1; rowIndex < rows.size(); rowIndex++) {
      List<String> row = rows.get(rowIndex);
      List<Map.Entry<String, String>> path = outlinePath(row, unitColumn, chapterColumn, topicColumn, rowIndex);
      Integer parentId = null;
      for (Map.Entry<String, String> node : path) {
        SyllabusItem item = findOutlineItem(existing, parentId, node.getValue());
        if (item == null) {
          item = createOutlineItem(syllabusId, parentId, node, existing);
          created++;
        } else {
          reused++;
        }
        parentId = item.getId();
        if ("TOPIC".equals(node.getKey()))
          updateOutlineTopic(item, row, hoursColumn, descriptionColumn, rowIndex);
      }
    }
    return new int[] {created, reused};
  }

  private List<Map.Entry<String, String>> outlinePath(
      List<String> row, int unitColumn, int chapterColumn, int topicColumn, int rowIndex) {
    List<Map.Entry<String, String>> path = new ArrayList<>();
    String unit = cell(row, unitColumn);
    String chapter = cell(row, chapterColumn);
    String topic = cell(row, topicColumn);
    if (!unit.isBlank()) path.add(Map.entry("UNIT", unit));
    if (!chapter.isBlank()) path.add(Map.entry("CHAPTER", chapter));
    if (!topic.isBlank()) path.add(Map.entry("TOPIC", topic));
    if (!topic.isBlank() && chapter.isBlank())
      throw new IllegalArgumentException("Row " + (rowIndex + 1) + ": a topic needs its chapter");
    for (Map.Entry<String, String> node : path)
      if (node.getValue().length() > 255)
        throw new IllegalArgumentException("Row " + (rowIndex + 1) + ": a title is longer than 255 characters");
    return path;
  }

  private SyllabusItem findOutlineItem(List<SyllabusItem> existing, Integer parentId, String title) {
    return existing.stream()
        .filter(item -> Objects.equals(item.getParentId(), parentId)
            && item.getTitle().equalsIgnoreCase(title))
        .findFirst().orElse(null);
  }

  /** Persists each new node immediately because the next hierarchy level needs its generated ID. */
  private SyllabusItem createOutlineItem(
      Integer syllabusId, Integer parentId, Map.Entry<String, String> node, List<SyllabusItem> existing) {
    SyllabusItem item = new SyllabusItem();
    item.setOrganizationId(current.organizationId());
    item.setSyllabusId(syllabusId);
    item.setParentId(parentId);
    item.setItemType(node.getKey());
    item.setTitle(node.getValue());
    item.setSortOrder((int) existing.stream()
        .filter(candidate -> Objects.equals(candidate.getParentId(), parentId)).count());
    item.setCreatedBy(current.userId());
    existing.add(item);
    return items.save(item);
  }

  private void updateOutlineTopic(
      SyllabusItem item, List<String> row, int hoursColumn, int descriptionColumn, int rowIndex) {
    item.setDescription(cell(row, descriptionColumn));
    String hours = cell(row, hoursColumn).replace(',', '.');
    if (!hours.isBlank())
      try {
        item.setEstimatedMinutes((int) Math.round(Double.parseDouble(hours) * 60));
      } catch (NumberFormatException ex) {
        throw new IllegalArgumentException("Row " + (rowIndex + 1) + ": invalid hours value");
      }
    items.save(item);
  }

  /** Reads CSV or the first workbook sheet while keeping file parsing failures attached. */
  private List<List<String>> readOutlineRows(MultipartFile file, String name) {
    List<List<String>> rows = new ArrayList<>();
    try {
      if (name.endsWith(".csv")) {
        try (BufferedReader reader =
            new BufferedReader(new InputStreamReader(file.getInputStream()))) {
          String line;
          while ((line = reader.readLine()) != null)
            rows.add(Arrays.stream(line.split(",", -1)).map(String::trim).toList());
        }
      } else {
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
          if (workbook.getNumberOfSheets() > 0) {
            DataFormatter formatter = new DataFormatter();
            for (Row row : workbook.getSheetAt(0)) {
              List<String> cells = new ArrayList<>();
              for (int index = 0; index < Math.max(row.getLastCellNum(), 0); index++)
                cells.add(formatter.formatCellValue(row.getCell(index)).trim());
              rows.add(cells);
            }
          }
        }
      }
    } catch (IOException | RuntimeException e) {
      throw new IllegalArgumentException("The file could not be read as a spreadsheet", e);
    }
    return rows;
  }

  private int column(List<String> header, String... names) {
    for (int i = 0; i < header.size(); i++)
      if (Arrays.asList(names).contains(header.get(i))) return i;
    return -1;
  }

  private String cell(List<String> row, int index) {
    return index < 0 || index >= row.size() ? "" : row.get(index).trim();
  }

  @Transactional
  public ApiResponseDto<?> editBlock(Integer id, Integer blockId, com.ellifo.backend.dto.SyllabusRequestDto b) {
    SyllabusContentBlock x = block(id, blockId);
    requireConcurrencyStamp(x.getConcurrencyStamp(), b.getConcurrencyStamp());
    if (b.getBlockType() != null) x.setBlockType(b.getBlockType());
    if (b.getPurpose() != null) x.setPurpose(b.getPurpose());
    if (b.getTitle() != null) x.setTitle(b.getTitle());
    if (b.getBodyHtml() != null) x.setBodyHtml(b.getBodyHtml());
    if (b.getDescription() != null) x.setDescription(b.getDescription());
    if (b.getUrl() != null) x.setUrl(b.getUrl());
    if (b.getSortOrder() != null) x.setSortOrder(b.getSortOrder());
    x.setConcurrencyStamp(x.getConcurrencyStamp() + 1);
    x.setUpdatedBy(current.userId());
    blocks.save(x);
    return ApiResponseDto.success("Content block updated", blockView(x));
  }

  private void requireConcurrencyStamp(Integer currentStamp, Integer requestedStamp) {
    if (requestedStamp == null) {
      throw new com.ellifo.backend.exception.ApiContractException(
          org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
          null,
          "concurrency_stamp is required",
          Map.of());
    }
    if (!requestedStamp.equals(currentStamp)) {
      throw new com.ellifo.backend.exception.ApiContractException(
          org.springframework.http.HttpStatus.CONFLICT,
          "STALE",
          "This was changed by someone else since you opened it. Reload to see the latest version.",
          Map.of());
    }
  }

  @Transactional
  public ApiResponseDto<?> deleteBlock(Integer id, Integer blockId) {
    SyllabusContentBlock x = block(id, blockId);
    x.setStatus("RETIRED");
    blocks.save(x);
    return ApiResponseDto.success("Content block retired", null);
  }

  private record MappingCopyReference(Integer sourceId, Integer targetId) {}

  private String syllabusMappingKey(SyllabusMapping mapping) {
    return syllabusMappingKey(mapping.getSyllabusId(), mapping.getStandardId(), mapping.getSubjectId());
  }

  private String syllabusMappingKey(Integer syllabusId, Integer standardId, Integer subjectId) {
    return syllabusId + "|" + standardId + "|" + subjectId;
  }

  private void copyCustomizationsBatch(List<MappingCopyReference> copies) {
    if (copies.isEmpty()) return;
    Integer organizationId = current.organizationId();
    Integer userId = current.userId();
    Map<Integer, Integer> targetBySource = copies.stream().collect(
        java.util.stream.Collectors.toMap(
            MappingCopyReference::sourceId, MappingCopyReference::targetId, (first, ignored) -> first));
    List<Integer> sourceIds = copies.stream().map(MappingCopyReference::sourceId).toList();
    List<SyllabusMappingOverride> overrideCopies = new ArrayList<>();
    for (SyllabusMappingOverride old : overrides.findAllByOrganizationIdAndMappingIdIn(organizationId, sourceIds)) {
      SyllabusMappingOverride copy = new SyllabusMappingOverride();
      copy.setOrganizationId(organizationId);
      copy.setMappingId(targetBySource.get(old.getMappingId()));
      copy.setEntityType(old.getEntityType());
      copy.setSourceId(old.getSourceId());
      copy.setReplacementId(old.getReplacementId());
      copy.setReason(old.getReason());
      copy.setCreatedBy(userId);
      overrideCopies.add(copy);
    }
    overrides.saveAll(overrideCopies);
    List<SyllabusContentReference> referenceCopies = new ArrayList<>();
    for (SyllabusContentReference old : contentReferences.findAllByOrganizationIdAndMappingIdIn(organizationId, sourceIds)) {
      SyllabusContentReference copy = new SyllabusContentReference();
      copy.setOrganizationId(organizationId);
      copy.setMappingId(targetBySource.get(old.getMappingId()));
      copy.setItemId(old.getItemId());
      copy.setBlockId(old.getBlockId());
      copy.setReferrerType(old.getReferrerType());
      copy.setReferrerId(old.getReferrerId());
      copy.setHistorical(old.isHistorical());
      copy.setCreatedBy(userId);
      referenceCopies.add(copy);
    }
    contentReferences.saveAll(referenceCopies);
    List<SyllabusMappingPosition> positionCopies = new ArrayList<>();
    for (SyllabusMappingPosition old : positions.findAllByMappingIdIn(sourceIds)) {
      SyllabusMappingPosition copy = new SyllabusMappingPosition();
      copy.setMappingId(targetBySource.get(old.getMappingId()));
      copy.setEntityType(old.getEntityType());
      copy.setEntityId(old.getEntityId());
      copy.setSortOrder(old.getSortOrder());
      positionCopies.add(copy);
    }
    positions.saveAll(positionCopies);
  }

  private boolean canViewLibrary() {
    try {
      permissionEvaluator.requireAny(
          SecurityContextHolder.getContext().getAuthentication(),
          true,
          "VIEW_SYLLABUS",
          "ADD_SYLLABUS",
          "EDIT_SYLLABUS",
          "DELETE_SYLLABUS",
          "MANAGE_SYLLABUS_MAPPING");
      return true;
    } catch (org.springframework.security.access.AccessDeniedException e) {
      return false;
    }
  }

  private boolean canViewMapping(SyllabusMapping mapping) {
    if (canViewLibrary()) return true;
    User user = current.requireUser(current.userId());
    String role = current.role();
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      List<Student> family =
          "STUDENT".equals(role)
              ? students
                  .findFirstByOrganization_IdAndEmailIgnoreCase(
                      current.organizationId(), user.getEmail())
                  .map(List::of)
                  .orElse(List.of())
              : students.findAllByOrganization_IdAndParentEmailIgnoreCase(
                  current.organizationId(), user.getEmail());
      for (Student student : family)
        if (studentStandards
            .findAllByStudent_IdAndOrganization_IdOrderByIdDesc(
                student.getId(), current.organizationId())
            .stream()
            .anyMatch(
                ss ->
                    ss.getAcademicYear().getId().equals(mapping.getAcademicYearId())
                        && ss.getStandard().getId().equals(mapping.getStandardId()))) return true;
      return false;
    }
    if ("TEACHER".equals(role))
      return teacherAssignments.findForUser(user.getId(), current.organizationId()).stream()
          .anyMatch(
              a ->
                  a.getAcademicYear().getId().equals(mapping.getAcademicYearId())
                      && a.getStandard().getId().equals(mapping.getStandardId())
                      && a.getSubject().getId().equals(mapping.getSubjectId()));
    return false;
  }

  private Syllabus requireSyllabus(Integer id) {
    return syllabi
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Syllabus not found"));
  }

  private SyllabusMapping mapping(Integer id) {
    return mappings
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Syllabus mapping not found"));
  }

  private Map<String, Object> mappingView(SyllabusMapping m) {
    return mappingViews(List.of(m)).get(0);
  }

  /** Loads mapping labels in bounded batches, avoiding four lookups per response row. */
  private List<Map<String, Object>> mappingViews(List<SyllabusMapping> rows) {
    if (rows.isEmpty()) return List.of();
    Integer organizationId = current.organizationId();
    List<Integer> syllabusIds = rows.stream().map(SyllabusMapping::getSyllabusId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> yearIds = rows.stream().map(SyllabusMapping::getAcademicYearId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> standardIds = rows.stream().map(SyllabusMapping::getStandardId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> subjectIds = rows.stream().map(SyllabusMapping::getSubjectId)
        .filter(Objects::nonNull).distinct().toList();
    Map<Integer, Syllabus> syllabusById = syllabusIds.isEmpty() ? Map.of()
        : syllabi.findAllByOrganizationIdAndIdIn(organizationId, syllabusIds).stream()
            .collect(java.util.stream.Collectors.toMap(Syllabus::getId, value -> value));
    Map<Integer, AcademicYear> yearById = yearIds.isEmpty() ? Map.of()
        : years.findAllByOrganization_IdAndIdIn(organizationId, yearIds).stream()
            .collect(java.util.stream.Collectors.toMap(AcademicYear::getId, value -> value));
    Map<Integer, Standard> standardById = standardIds.isEmpty() ? Map.of()
        : standards.findAllByOrganization_IdAndIdIn(organizationId, standardIds).stream()
            .collect(java.util.stream.Collectors.toMap(Standard::getId, value -> value));
    Map<Integer, Subject> subjectById = subjectIds.isEmpty() ? Map.of()
        : subjects.findAllByOrganization_IdAndIdIn(organizationId, subjectIds).stream()
            .collect(java.util.stream.Collectors.toMap(Subject::getId, value -> value));
    return rows.stream().map(row -> mappingView(
        row, syllabusById, yearById, standardById, subjectById)).toList();
  }

  private Map<String, Object> mappingView(
      SyllabusMapping m,
      Map<Integer, Syllabus> syllabusById,
      Map<Integer, AcademicYear> yearById,
      Map<Integer, Standard> standardById,
      Map<Integer, Subject> subjectById) {
    Map<String, Object> x = new LinkedHashMap<>();
    x.put("id", m.getId());
    x.put("organization_id", m.getOrganizationId());
    x.put("syllabus_id", m.getSyllabusId());
    x.put("academic_year_id", m.getAcademicYearId());
    x.put("standard_id", m.getStandardId());
    x.put("subject_id", m.getSubjectId());
    x.put("status", m.getStatus());
    x.put("active_slot", m.getActiveSlot());
    x.put("notes", m.getNotes());
    x.put("carried_from_mapping_id", m.getCarriedFromMappingId());
    Syllabus syllabus = syllabusById.get(m.getSyllabusId());
    if (syllabus != null) {
      x.put("syllabus", Map.of("id", syllabus.getId(), "title", syllabus.getTitle(), "status", syllabus.getStatus()));
      x.put("label", syllabus.getTitle());
    }
    AcademicYear year = yearById.get(m.getAcademicYearId());
    if (year != null) x.put("academic_year", Map.of("id", year.getId(), "name", year.getName()));
    Standard standard = standardById.get(m.getStandardId());
    if (standard != null)
      x.put("standard", Map.of(
          "id", standard.getId(),
          "class_name", Objects.toString(standard.getClassName(), ""),
          "section", Objects.toString(standard.getSection(), ""),
          "stream", Objects.toString(standard.getStream(), "")));
    Subject subject = subjectById.get(m.getSubjectId());
    if (subject != null) x.put("subject", Map.of("id", subject.getId(), "name", subject.getName()));
    return x;
  }

  private SyllabusItem requireSyllabusItem(Integer sid, Integer id) {
    requireSyllabus(sid);
    return items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), sid).stream()
        .filter(i -> i.getId().equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Syllabus item not found"));
  }

  private SyllabusContentBlock block(Integer sid, Integer id) {
    requireSyllabus(sid);
    return blocks.findAllByOrganizationIdAndSyllabusId(current.organizationId(), sid).stream()
        .filter(b -> b.getId().equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Content block not found"));
  }

  private void applySyllabusRequest(Syllabus s, com.ellifo.backend.dto.SyllabusRequestDto b) {
    if (b.getTitle() != null) s.setTitle(b.getTitle());
    if (b.getBoard() != null) s.setBoard(b.getBoard());
    if (b.getClassName() != null) s.setClassName(b.getClassName());
    if (b.getSubjectName() != null) s.setSubjectName(b.getSubjectName());
    if (b.getStream() != null) s.setStream(b.getStream());
    if (b.getLanguage() != null) s.setLanguage(b.getLanguage());
    if (b.getDescription() != null) s.setDescription(b.getDescription());
    if (b.getLearningObjectives() != null) s.setLearningObjectives(b.getLearningObjectives());
  }

  private Map<String, Object> toSyllabusResponse(Syllabus s) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", s.getId());
    m.put("organization_id", s.getOrganizationId());
    m.put("title", s.getTitle());
    m.put("board", s.getBoard());
    m.put("class_name", s.getClassName());
    m.put("subject_name", s.getSubjectName());
    m.put("stream", s.getStream());
    m.put("language", s.getLanguage());
    m.put("description", s.getDescription());
    m.put("learning_objectives", s.getLearningObjectives());
    m.put("status", s.getStatus());
    m.put("concurrency_stamp", s.getConcurrencyStamp());
    return m;
  }

  private Map<String, Object> itemView(SyllabusItem i) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", i.getId());
    view.put("syllabus_id", i.getSyllabusId());
    view.put("parent_id", i.getParentId());
    view.put("item_type", i.getItemType());
    view.put("title", i.getTitle());
    view.put("description", i.getDescription());
    view.put("learning_objectives", i.getLearningObjectives());
    view.put("learning_outcomes", i.getLearningOutcomes());
    view.put("estimated_minutes", i.getEstimatedMinutes());
    view.put("sort_order", i.getSortOrder());
    view.put("status", i.getStatus());
    view.put("sharing", i.getOriginMappingId() == null ? "LIBRARY" : "MAPPING");
    view.put("source_item_id", i.getSourceItemId());
    view.put("concurrency_stamp", i.getConcurrencyStamp());
    view.put("updated_at", i.getUpdatedAt());
    view.put("block_count", blocks.countByOrganizationIdAndSyllabusIdAndItemIdAndStatus(
        current.organizationId(), i.getSyllabusId(), i.getId(), "ACTIVE"));
    List<Integer> mappingIds = mappings.findAllByOrganizationIdAndSyllabusId(
        current.organizationId(), i.getSyllabusId()).stream().map(SyllabusMapping::getId).toList();
    view.put("reference_count", mappingIds.isEmpty() ? 0L
        : contentReferences.countByOrganizationIdAndMappingIdInAndItemId(
            current.organizationId(), mappingIds, i.getId()));
    return view;
  }

  private Map<String, Object> blockView(SyllabusContentBlock b) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", b.getId());
    m.put("syllabus_id", b.getSyllabusId());
    m.put("item_id", b.getItemId());
    m.put("block_type", b.getBlockType());
    m.put("purpose", b.getPurpose());
    m.put("title", b.getTitle());
    m.put("body_html", b.getBodyHtml());
    m.put("description", b.getDescription());
    m.put("url", b.getUrl());
    m.put("file_name", b.getFileName());
    m.put("file_type", b.getFileType());
    m.put("sort_order", b.getSortOrder());
    m.put("status", b.getStatus());
    return m;
  }

  private Integer number(Object v) {
    try {
      return v == null ? null : Integer.valueOf(String.valueOf(v));
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid numeric value");
    }
  }
}
