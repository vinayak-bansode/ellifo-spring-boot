package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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
    Integer year =
        current.requireUser(current.userId()).getOrganization().getCurrentAcademicYear().getId();
    return ApiResponseDto.success(
        mappings.findAllByOrganizationIdAndAcademicYearId(current.organizationId(), year).stream()
            .filter(this::canViewMapping)
            .map(this::mappingView)
            .toList());
  }

  public ApiResponseDto<?> youtube(Map<String, String> q) {
    String raw = q.getOrDefault("url", q.getOrDefault("video_id", ""));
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
    find(id);
    if ("items".equals(kind)) {
      SyllabusItem item = item(id, recordId);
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
  public ApiResponseDto<?> dependencies(Integer id, Map<String, String> q) {
    find(id);
    String type = q.getOrDefault("entity_type", "ITEM").toUpperCase(Locale.ROOT);
    Integer entityId = number(q.get("entity_id")), mappingId = number(q.get("mapping_id"));
    if (entityId == null || !Set.of("ITEM", "BLOCK").contains(type))
      throw new IllegalArgumentException("entity_type and entity_id are required");
    if ("ITEM".equals(type)) item(id, entityId);
    else block(id, entityId);
    List<SyllabusMapping> applicable =
        mappingId == null
            ? mappings.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id)
            : List.of(mapping(mappingId));
    List<Map<String, Object>> referenced = new ArrayList<>();
    for (SyllabusMapping m : applicable) {
      List<SyllabusContentReference> refs =
          contentReferences
              .findAllByOrganizationIdAndMappingId(current.organizationId(), m.getId())
              .stream()
              .filter(
                  r ->
                      "ITEM".equals(type)
                          ? Objects.equals(r.getItemId(), entityId)
                          : Objects.equals(r.getBlockId(), entityId))
              .toList();
      if (!refs.isEmpty()) {
        Map<String, Object> summary = mappingView(m);
        summary.put("reference_count", refs.size());
        referenced.add(summary);
      }
    }
    String action = q.getOrDefault("action", "EDIT").toUpperCase(Locale.ROOT);
    return ApiResponseDto.success(
        Map.of(
            "action",
            action,
            "context",
            mappingId == null ? "LIBRARY" : "MAPPING",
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
  public ApiResponseDto<?> reorderItems(Integer id, Map<String, Object> b) {
    find(id);
    Object raw = b.get("ordered_ids");
    if (!(raw instanceof List<?> ids))
      throw new IllegalArgumentException("ordered_ids is required");
    List<SyllabusItem> all =
        items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id);
    int order = 0;
    for (Object v : ids) {
      int itemId = number(v);
      SyllabusItem item =
          all.stream()
              .filter(x -> x.getId().equals(itemId))
              .findFirst()
              .orElseThrow(() -> new IllegalArgumentException("Syllabus item not found"));
      item.setSortOrder(order++);
      items.save(item);
    }
    return ApiResponseDto.success("Items reordered", null);
  }

  @Transactional
  public ApiResponseDto<?> moveItem(Integer id, Integer itemId, Map<String, Object> b) {
    SyllabusItem item = item(id, itemId);
    Integer parent = number(b.get("parent_id"));
    if (parent != null) item(id, parent);
    item.setParentId(parent);
    if (b.get("sort_order") != null) item.setSortOrder(number(b.get("sort_order")));
    item.setConcurrencyStamp(item.getConcurrencyStamp() + 1);
    items.save(item);
    return ApiResponseDto.success("Item moved", itemView(item));
  }

  @Transactional
  public ApiResponseDto<?> setLock(Integer id, Integer itemId, Map<String, Object> b) {
    item(id, itemId);
    Integer mappingId = number(b.get("mapping_id"));
    if (mappingId == null) throw new IllegalArgumentException("mapping_id is required");
    mapping(mappingId);
    boolean locked = !Boolean.FALSE.equals(b.get("locked"));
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
  public ApiResponseDto<?> reorderBlocks(Integer id, Map<String, Object> b) {
    find(id);
    Object raw = b.get("ordered_ids");
    if (!(raw instanceof List<?> ids))
      throw new IllegalArgumentException("ordered_ids is required");
    List<SyllabusContentBlock> all =
        blocks.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id);
    int order = 0;
    for (Object v : ids) {
      int blockId = number(v);
      SyllabusContentBlock block =
          all.stream()
              .filter(x -> x.getId().equals(blockId))
              .findFirst()
              .orElseThrow(() -> new IllegalArgumentException("Content block not found"));
      block.setSortOrder(order++);
      blocks.save(block);
    }
    return ApiResponseDto.success("Blocks reordered", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> mappings(Map<String, String> q) {
    Integer year =
        q.get("academic_year_id") == null
            ? current
                .requireUser(current.userId())
                .getOrganization()
                .getCurrentAcademicYear()
                .getId()
            : Integer.valueOf(q.get("academic_year_id"));
    List<SyllabusMapping> rows =
        mappings.findAllByOrganizationIdAndAcademicYearId(current.organizationId(), year);
    if (q.get("syllabus_id") != null)
      rows =
          rows.stream()
              .filter(m -> m.getSyllabusId().equals(Integer.valueOf(q.get("syllabus_id"))))
              .toList();
    if (q.get("status") != null)
      rows = rows.stream().filter(m -> m.getStatus().equalsIgnoreCase(q.get("status"))).toList();
    int total = rows.size(),
        page = q.get("page") == null ? 1 : Integer.parseInt(q.get("page")),
        limit = q.get("limit") == null ? 50 : Integer.parseInt(q.get("limit"));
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
  public ApiResponseDto<?> createMapping(Map<String, Object> b) {
    int sid = number(b.get("syllabus_id"));
    Syllabus syl = find(sid);
    int year =
        b.get("academic_year_id") == null
            ? current
                .requireUser(current.userId())
                .getOrganization()
                .getCurrentAcademicYear()
                .getId()
            : number(b.get("academic_year_id"));
    List<?> assignments = b.get("assignments") instanceof List<?> list ? list : List.of(b);
    List<Map<String, Object>> created = new ArrayList<>();
    for (Object a : assignments) {
      if (!(a instanceof Map<?, ?> row)) continue;
      int standard = number(row.get("standard_id")), subject = number(row.get("subject_id"));
      standards
          .findByIdAndOrganization_Id(standard, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Standard not found"));
      subjects
          .findByIdAndOrganization_Id(subject, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Subject not found"));
      SyllabusMapping m = new SyllabusMapping();
      m.setOrganizationId(current.organizationId());
      m.setSyllabusId(syl.getId());
      m.setAcademicYearId(year);
      m.setStandardId(standard);
      m.setSubjectId(subject);
      m.setNotes(text(b.get("notes")));
      m.setStatus("ACTIVE");
      m.setCreatedBy(current.userId());
      mappings.save(m);
      created.add(mappingView(m));
    }
    return ApiResponseDto.success("Syllabus mappings created", Map.of("mappings", created));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> getMapping(Integer id) {
    return ApiResponseDto.success(mappingView(mapping(id)));
  }

  @Transactional
  public ApiResponseDto<?> updateMapping(Integer id, Map<String, Object> b) {
    SyllabusMapping m = mapping(id);
    if (b.get("status") != null) m.setStatus(text(b.get("status")));
    if (b.containsKey("notes")) m.setNotes(text(b.get("notes")));
    m.setUpdatedBy(current.userId());
    mappings.save(m);
    return ApiResponseDto.success("Syllabus mapping updated", mappingView(m));
  }

  @Transactional
  public ApiResponseDto<?> retireMapping(Integer id) {
    SyllabusMapping m = mapping(id);
    m.setStatus("RETIRED");
    m.setRetiredAt(java.time.Instant.now());
    m.setRetiredBy(current.userId());
    mappings.save(m);
    return ApiResponseDto.success("Syllabus mapping retired", mappingView(m));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> mappingOptions(Map<String, String> q) {
    Integer year =
        q.get("academic_year_id") == null
            ? current
                .requireUser(current.userId())
                .getOrganization()
                .getCurrentAcademicYear()
                .getId()
            : Integer.valueOf(q.get("academic_year_id"));
    List<Map<String, Object>> classes =
        standards
            .findAllByOrganization_IdAndAcademicYear_Id(current.organizationId(), year)
            .stream()
            .map(
                s ->
                    Map.<String, Object>of(
                        "id",
                        s.getId(),
                        "class_name",
                        Objects.toString(s.getClassName(), ""),
                        "section",
                        Objects.toString(s.getSection(), ""),
                        "subjects",
                        subjects
                            .findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
                                current.organizationId(), s.getId(), year)
                            .stream()
                            .map(x -> Map.of("id", x.getId(), "name", x.getName()))
                            .toList()))
            .toList();
    return ApiResponseDto.success(Map.of("classes", classes));
  }

  @Transactional
  public ApiResponseDto<?> addCourse(Map<String, Object> b) {
    int standard = number(b.get("standard_id"));
    String name = required(b, "course_name");
    int year =
        b.get("academic_year_id") == null
            ? current
                .requireUser(current.userId())
                .getOrganization()
                .getCurrentAcademicYear()
                .getId()
            : number(b.get("academic_year_id"));
    standards
        .findByIdAndOrganization_Id(standard, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Standard not found"));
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
  public ApiResponseDto<?> renameCourse(Map<String, Object> b) {
    String from = required(b, "from"), to = required(b, "to");
    List<SyllabusClassCourse> rows =
        classCourses.findAllByOrganizationIdAndAcademicYearId(
            current.organizationId(),
            current
                .requireUser(current.userId())
                .getOrganization()
                .getCurrentAcademicYear()
                .getId());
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
  public ApiResponseDto<?> carryForward(Map<String, Object> b, boolean commit) {
    int source = number(b.get("source_academic_year_id")),
        target = number(b.get("target_academic_year_id"));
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
    if (b.get("syllabus_id") != null)
      old =
          old.stream().filter(m -> m.getSyllabusId().equals(number(b.get("syllabus_id")))).toList();
    if (b.get("mapping_ids") instanceof List<?> selected) {
      Set<Integer> ids =
          selected.stream().map(this::number).collect(java.util.stream.Collectors.toSet());
      old = old.stream().filter(m -> ids.contains(m.getId())).toList();
    }
    List<Map<String, Object>> preview = new ArrayList<>();
    for (SyllabusMapping m : old) {
      Standard src =
          standards
              .findByIdAndOrganization_Id(m.getStandardId(), current.organizationId())
              .orElse(null);
      Subject srcSubject =
          subjects
              .findByIdAndOrganization_Id(m.getSubjectId(), current.organizationId())
              .orElse(null);
      Standard dst =
          src == null
              ? null
              : standards
                  .findAllByOrganization_IdAndAcademicYear_Id(current.organizationId(), target)
                  .stream()
                  .filter(
                      s ->
                          Objects.equals(s.getClassName(), src.getClassName())
                              && Objects.equals(s.getSection(), src.getSection())
                              && Objects.equals(s.getStream(), src.getStream()))
                  .findFirst()
                  .orElse(null);
      Subject dstSubject =
          dst == null || srcSubject == null
              ? null
              : subjects
                  .findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
                      current.organizationId(), dst.getId(), target)
                  .stream()
                  .filter(s -> s.getName().equalsIgnoreCase(srcSubject.getName()))
                  .findFirst()
                  .orElse(null);
      String status = dst == null || dstSubject == null ? "BLOCKED" : "READY";
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("source_mapping", mappingView(m));
      row.put(
          "target_standard",
          dst == null
              ? null
              : Map.of(
                  "id",
                  dst.getId(),
                  "class_name",
                  Objects.toString(dst.getClassName(), ""),
                  "section",
                  Objects.toString(dst.getSection(), ""),
                  "stream",
                  Objects.toString(dst.getStream(), "")));
      row.put(
          "target_subject",
          dstSubject == null
              ? null
              : Map.of("id", dstSubject.getId(), "name", dstSubject.getName()));
      row.put("existing_mapping_id", null);
      row.put("status", status);
      row.put(
          "issues",
          status.equals("READY")
              ? List.of()
              : List.of(
                  Map.of(
                      "code",
                      "TARGET_CLASS_OR_SUBJECT_NOT_FOUND",
                      "message",
                      "Matching class and subject were not found in target academic year")));
      preview.add(row);
    }
    Map<String, Object> yearData =
        Map.of(
            "source_academic_year",
            Map.of("id", sourceYear.getId(), "name", sourceYear.getName()),
            "target_academic_year",
            Map.of("id", targetYear.getId(), "name", targetYear.getName()),
            "rows",
            preview);
    if (!commit) return ApiResponseDto.success(yearData);
    List<Map<String, Object>> created = new ArrayList<>(), skipped = new ArrayList<>();
    for (Map<String, Object> row : preview) {
      if (!"READY".equals(row.get("status")))
        throw new IllegalArgumentException("Some selected assignments cannot be carried forward");
      Map<?, ?> src = (Map<?, ?>) row.get("source_mapping"),
          dst = (Map<?, ?>) row.get("target_standard"),
          sub = (Map<?, ?>) row.get("target_subject");
      boolean exists =
          mappings
              .findAllByOrganizationIdAndAcademicYearId(current.organizationId(), target)
              .stream()
              .anyMatch(
                  m ->
                      m.getSyllabusId().equals(src.get("syllabus_id"))
                          && m.getStandardId().equals(dst.get("id"))
                          && m.getSubjectId().equals(sub.get("id")));
      if (exists) {
        skipped.add(Map.of("source_mapping_id", src.get("id")));
        continue;
      }
      SyllabusMapping n = new SyllabusMapping();
      n.setOrganizationId(current.organizationId());
      n.setAcademicYearId(target);
      n.setSyllabusId(number(src.get("syllabus_id")));
      n.setStandardId(number(dst.get("id")));
      n.setSubjectId(number(sub.get("id")));
      n.setStatus("ACTIVE");
      n.setCarriedFromMappingId(number(src.get("id")));
      n.setNotes(text(src.get("notes")));
      n.setCreatedBy(current.userId());
      mappings.save(n);
      if (!Boolean.FALSE.equals(b.get("carry_customizations")))
        copyCustomizations(number(src.get("id")), n.getId());
      created.add(Map.of("source_mapping_id", src.get("id"), "mapping_id", n.getId()));
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("source_academic_year", yearData.get("source_academic_year"));
    result.put("target_academic_year", yearData.get("target_academic_year"));
    result.put("created", created);
    result.put("skipped", skipped);
    return ApiResponseDto.success(result);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> q) {
    List<Syllabus> rows = syllabi.findAllByOrganizationId(current.organizationId());
    if (q.get("status") != null)
      rows = rows.stream().filter(s -> q.get("status").equalsIgnoreCase(s.getStatus())).toList();
    return ApiResponseDto.success(rows.stream().map(this::view).toList());
  }

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> b) {
    Syllabus s = new Syllabus();
    s.setOrganizationId(current.organizationId());
    s.setCreatedBy(current.userId());
    apply(s, b);
    syllabi.save(s);
    return ApiResponseDto.success("Syllabus created", view(s));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(view(find(id)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> b) {
    Syllabus s = find(id);
    apply(s, b);
    s.setUpdatedBy(current.userId());
    s.setConcurrencyStamp(s.getConcurrencyStamp() + 1);
    syllabi.save(s);
    return ApiResponseDto.success("Syllabus updated", view(s));
  }

  @Transactional
  public ApiResponseDto<?> archive(Integer id, boolean archive) {
    Syllabus s = find(id);
    s.setStatus(archive ? "ARCHIVED" : "ACTIVE");
    s.setUpdatedBy(current.userId());
    s.setConcurrencyStamp(s.getConcurrencyStamp() + 1);
    syllabi.save(s);
    return ApiResponseDto.success(archive ? "Syllabus archived" : "Syllabus restored", view(s));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> tree(Integer id, Map<String, String> q) {
    Syllabus s = find(id);
    SyllabusMapping mapping =
        q.get("mapping_id") == null ? null : mapping(Integer.valueOf(q.get("mapping_id")));
    if (mapping != null) {
      if (!mapping.getSyllabusId().equals(id) || !canViewMapping(mapping))
        throw new org.springframework.security.access.AccessDeniedException(
            "You cannot view this class syllabus");
    } else if (!canViewLibrary())
      throw new org.springframework.security.access.AccessDeniedException(
          "A class mapping is required to view this syllabus");
    List<Map<String, Object>> its =
        items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id).stream()
            .filter(i -> "ACTIVE".equals(i.getStatus()))
            .sorted(Comparator.comparing(SyllabusItem::getSortOrder))
            .map(this::itemView)
            .toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("syllabus", view(s));
    data.put("items", its);
    if (mapping != null) data.put("mapping", mappingView(mapping));
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> usage(Integer id) {
    find(id);
    List<Map<String, Object>> data = new ArrayList<>();
    for (SyllabusMapping m :
        mappings.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id)) {
      Map<String, Object> row = mappingView(m);
      row.put(
          "customization_count",
          overrides
              .findAllByOrganizationIdAndMappingId(current.organizationId(), m.getId())
              .size());
      row.put(
          "reference_count",
          contentReferences
              .findAllByOrganizationIdAndMappingId(current.organizationId(), m.getId())
              .size());
      data.add(row);
    }
    return ApiResponseDto.success(data);
  }

  @Transactional
  public ApiResponseDto<?> addItem(Integer id, Map<String, Object> b) {
    Syllabus s = find(id);
    SyllabusItem i = new SyllabusItem();
    i.setOrganizationId(current.organizationId());
    i.setSyllabusId(id);
    i.setCreatedBy(current.userId());
    i.setItemType(text(b.getOrDefault("item_type", "CHAPTER")));
    i.setTitle(required(b, "title"));
    i.setParentId(number(b.get("parent_id")));
    i.setDescription(text(b.get("description")));
    i.setLearningObjectives(text(b.get("learning_objectives")));
    i.setLearningOutcomes(text(b.get("learning_outcomes")));
    i.setEstimatedMinutes(number(b.get("estimated_minutes")));
    i.setSortOrder(
        number(b.get("sort_order")) == null
            ? items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), id).size()
            : number(b.get("sort_order")));
    items.save(i);
    s.setConcurrencyStamp(s.getConcurrencyStamp() + 1);
    syllabi.save(s);
    return ApiResponseDto.success("Syllabus item created", itemView(i));
  }

  @Transactional
  public ApiResponseDto<?> editItem(Integer id, Integer itemId, Map<String, Object> b) {
    SyllabusItem i = item(id, itemId);
    if (b.containsKey("title")) i.setTitle(required(b, "title"));
    if (b.containsKey("item_type")) i.setItemType(text(b.get("item_type")));
    if (b.containsKey("parent_id")) i.setParentId(number(b.get("parent_id")));
    if (b.containsKey("description")) i.setDescription(text(b.get("description")));
    if (b.containsKey("learning_objectives"))
      i.setLearningObjectives(text(b.get("learning_objectives")));
    if (b.containsKey("learning_outcomes")) i.setLearningOutcomes(text(b.get("learning_outcomes")));
    if (b.containsKey("sort_order")) i.setSortOrder(number(b.get("sort_order")));
    i.setUpdatedBy(current.userId());
    i.setConcurrencyStamp(i.getConcurrencyStamp() + 1);
    items.save(i);
    return ApiResponseDto.success("Syllabus item updated", itemView(i));
  }

  @Transactional
  public ApiResponseDto<?> deleteItem(Integer id, Integer itemId) {
    SyllabusItem i = item(id, itemId);
    i.setStatus("RETIRED");
    i.setConcurrencyStamp(i.getConcurrencyStamp() + 1);
    items.save(i);
    return ApiResponseDto.success("Syllabus item retired", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> blocks(Integer id, Integer itemId, Map<String, String> q) {
    item(id, itemId);
    if (q.get("mapping_id") != null
        && !canViewMapping(mapping(Integer.valueOf(q.get("mapping_id")))))
      throw new org.springframework.security.access.AccessDeniedException(
          "You cannot view this class syllabus");
    if (q.get("mapping_id") == null && !canViewLibrary())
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
  public ApiResponseDto<?> addBlock(Integer id, Map<String, Object> b) {
    find(id);
    Integer itemId = number(b.get("item_id"));
    item(id, itemId);
    SyllabusContentBlock x = new SyllabusContentBlock();
    x.setOrganizationId(current.organizationId());
    x.setSyllabusId(id);
    x.setItemId(itemId);
    x.setBlockType(text(b.getOrDefault("block_type", "TEXT")));
    x.setPurpose(text(b.getOrDefault("purpose", "NOTES")));
    x.setTitle(text(b.get("title")));
    x.setBodyHtml(text(b.get("body_html")));
    x.setDescription(text(b.get("description")));
    x.setUrl(text(b.get("url")));
    x.setEstimatedMinutes(number(b.get("estimated_minutes")));
    x.setSortOrder(number(b.get("sort_order")) == null ? 0 : number(b.get("sort_order")));
    x.setCreatedBy(current.userId());
    blocks.save(x);
    return ApiResponseDto.success("Content block created", Map.of("block", blockView(x)));
  }

  @Transactional
  public ApiResponseDto<?> uploadBlock(Integer id, MultipartFile file, Map<String, String> q) {
    find(id);
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("No file uploaded");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("The file is larger than 25 MB");
    Integer itemId = number(q.get("item_id"));
    item(id, itemId);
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
    b.setPurpose(q.getOrDefault("purpose", "NOTES"));
    b.setTitle(q.get("title") == null ? file.getOriginalFilename() : q.get("title"));
    b.setDescription(q.get("description"));
    b.setFileKey(name);
    b.setFileName(file.getOriginalFilename());
    b.setFileType(file.getContentType());
    b.setFileSize((int) file.getSize());
    b.setCreatedBy(current.userId());
    blocks.save(b);
    return ApiResponseDto.success("Attachment uploaded", Map.of("block", blockView(b)));
  }

  public ResponseEntity<Resource> file(Integer id, Integer blockId, Map<String, String> q) {
    SyllabusContentBlock b = block(id, blockId);
    if (q.get("mapping_id") != null
        && !canViewMapping(mapping(Integer.valueOf(q.get("mapping_id")))))
      throw new org.springframework.security.access.AccessDeniedException(
          "You cannot view this class syllabus");
    if (q.get("mapping_id") == null && !canViewLibrary())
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
    find(id);
    if (file == null || file.isEmpty())
      throw new IllegalArgumentException("Choose an Excel or CSV file to import");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("The file is larger than 25 MB");
    String name = Objects.toString(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
    if (!name.matches(".*\\.(xlsx|xls|csv)$"))
      throw new IllegalArgumentException("Import an .xlsx, .xls or .csv file");
    List<List<String>> rows = new ArrayList<>();
    try {
      if (name.endsWith(".csv")) {
        try (BufferedReader reader =
            new BufferedReader(new InputStreamReader(file.getInputStream()))) {
          String line;
          while ((line = reader.readLine()) != null)
            rows.add(Arrays.stream(line.split(",", -1)).map(String::trim).toList());
        }
      } else
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
          if (wb.getNumberOfSheets() > 0) {
            DataFormatter fmt = new DataFormatter();
            for (Row row : wb.getSheetAt(0)) {
              List<String> cells = new ArrayList<>();
              for (int i = 0; i < Math.max(row.getLastCellNum(), 0); i++)
                cells.add(fmt.formatCellValue(row.getCell(i)).trim());
              rows.add(cells);
            }
          }
        }
    } catch (IOException | RuntimeException e) {
      throw new IllegalArgumentException("The file could not be read as a spreadsheet", e);
    }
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
    int created = 0, reused = 0;
    for (int ri = 1; ri < rows.size(); ri++) {
      List<String> row = rows.get(ri);
      List<Map.Entry<String, String>> path = new ArrayList<>();
      String u = cell(row, unit), c = cell(row, chapter), t = cell(row, topic);
      if (!u.isBlank()) path.add(Map.entry("UNIT", u));
      if (!c.isBlank()) path.add(Map.entry("CHAPTER", c));
      if (!t.isBlank()) path.add(Map.entry("TOPIC", t));
      if (path.isEmpty()) continue;
      if (!t.isBlank() && c.isBlank())
        throw new IllegalArgumentException("Row " + (ri + 1) + ": a topic needs its chapter");
      Integer parent = null;
      for (var node : path) {
        if (node.getValue().length() > 255)
          throw new IllegalArgumentException(
              "Row " + (ri + 1) + ": a title is longer than 255 characters");
        Integer parentId = parent;
        SyllabusItem item =
            existing.stream()
                .filter(
                    x ->
                        Objects.equals(x.getParentId(), parentId)
                            && x.getTitle().equalsIgnoreCase(node.getValue()))
                .findFirst()
                .orElse(null);
        if (item == null) {
          item = new SyllabusItem();
          item.setOrganizationId(current.organizationId());
          item.setSyllabusId(id);
          item.setParentId(parent);
          item.setItemType(node.getKey());
          item.setTitle(node.getValue());
          item.setSortOrder(
              (int)
                  existing.stream().filter(x -> Objects.equals(x.getParentId(), parentId)).count());
          item.setCreatedBy(current.userId());
          existing.add(item);
          items.save(item);
          created++;
        } else reused++;
        parent = item.getId();
        if ("TOPIC".equals(node.getKey())) {
          item.setDescription(cell(row, description));
          String h = cell(row, hours).replace(',', '.');
          if (!h.isBlank())
            try {
              item.setEstimatedMinutes((int) Math.round(Double.parseDouble(h) * 60));
            } catch (NumberFormatException ex) {
              throw new IllegalArgumentException("Row " + (ri + 1) + ": invalid hours value");
            }
          items.save(item);
        }
      }
    }
    return ApiResponseDto.success(Map.of("created", created, "reused", reused));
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
  public ApiResponseDto<?> editBlock(Integer id, Integer blockId, Map<String, Object> b) {
    SyllabusContentBlock x = block(id, blockId);
    if (b.containsKey("block_type")) x.setBlockType(text(b.get("block_type")));
    if (b.containsKey("purpose")) x.setPurpose(text(b.get("purpose")));
    if (b.containsKey("title")) x.setTitle(text(b.get("title")));
    if (b.containsKey("body_html")) x.setBodyHtml(text(b.get("body_html")));
    if (b.containsKey("description")) x.setDescription(text(b.get("description")));
    if (b.containsKey("url")) x.setUrl(text(b.get("url")));
    if (b.containsKey("sort_order")) x.setSortOrder(number(b.get("sort_order")));
    x.setConcurrencyStamp(x.getConcurrencyStamp() + 1);
    x.setUpdatedBy(current.userId());
    blocks.save(x);
    return ApiResponseDto.success("Content block updated", blockView(x));
  }

  @Transactional
  public ApiResponseDto<?> deleteBlock(Integer id, Integer blockId) {
    SyllabusContentBlock x = block(id, blockId);
    x.setStatus("RETIRED");
    blocks.save(x);
    return ApiResponseDto.success("Content block retired", null);
  }

  private void copyCustomizations(Integer source, Integer target) {
    for (SyllabusMappingOverride old :
        overrides.findAllByOrganizationIdAndMappingId(current.organizationId(), source)) {
      SyllabusMappingOverride copy = new SyllabusMappingOverride();
      copy.setOrganizationId(current.organizationId());
      copy.setMappingId(target);
      copy.setEntityType(old.getEntityType());
      copy.setSourceId(old.getSourceId());
      copy.setReplacementId(old.getReplacementId());
      copy.setReason(old.getReason());
      copy.setCreatedBy(current.userId());
      overrides.save(copy);
    }
    for (SyllabusContentReference old :
        contentReferences.findAllByOrganizationIdAndMappingId(current.organizationId(), source)) {
      SyllabusContentReference copy = new SyllabusContentReference();
      copy.setOrganizationId(current.organizationId());
      copy.setMappingId(target);
      copy.setItemId(old.getItemId());
      copy.setBlockId(old.getBlockId());
      copy.setReferrerType(old.getReferrerType());
      copy.setReferrerId(old.getReferrerId());
      copy.setHistorical(old.isHistorical());
      copy.setCreatedBy(current.userId());
      contentReferences.save(copy);
    }
    for (SyllabusMappingPosition old : positions.findAllByMappingId(source)) {
      SyllabusMappingPosition copy = new SyllabusMappingPosition();
      copy.setMappingId(target);
      copy.setEntityType(old.getEntityType());
      copy.setEntityId(old.getEntityId());
      copy.setSortOrder(old.getSortOrder());
      positions.save(copy);
    }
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

  private Syllabus find(Integer id) {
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
    syllabi
        .findByIdAndOrganizationId(m.getSyllabusId(), m.getOrganizationId())
        .ifPresent(
            s -> {
              x.put(
                  "syllabus",
                  Map.of("id", s.getId(), "title", s.getTitle(), "status", s.getStatus()));
              x.put("label", s.getTitle());
            });
    years
        .findByIdAndOrganization_Id(m.getAcademicYearId(), m.getOrganizationId())
        .ifPresent(y -> x.put("academic_year", Map.of("id", y.getId(), "name", y.getName())));
    standards
        .findByIdAndOrganization_Id(m.getStandardId(), m.getOrganizationId())
        .ifPresent(
            s ->
                x.put(
                    "standard",
                    Map.of(
                        "id",
                        s.getId(),
                        "class_name",
                        Objects.toString(s.getClassName(), ""),
                        "section",
                        Objects.toString(s.getSection(), ""),
                        "stream",
                        Objects.toString(s.getStream(), ""))));
    subjects
        .findByIdAndOrganization_Id(m.getSubjectId(), m.getOrganizationId())
        .ifPresent(s -> x.put("subject", Map.of("id", s.getId(), "name", s.getName())));
    return x;
  }

  private SyllabusItem item(Integer sid, Integer id) {
    find(sid);
    return items.findAllByOrganizationIdAndSyllabusId(current.organizationId(), sid).stream()
        .filter(i -> i.getId().equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Syllabus item not found"));
  }

  private SyllabusContentBlock block(Integer sid, Integer id) {
    find(sid);
    return blocks.findAllByOrganizationIdAndSyllabusId(current.organizationId(), sid).stream()
        .filter(b -> b.getId().equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Content block not found"));
  }

  private void apply(Syllabus s, Map<String, Object> b) {
    if (b.get("title") != null) s.setTitle(required(b, "title"));
    else if (s.getTitle() == null) throw new IllegalArgumentException("Title is required");
    if (b.containsKey("board")) s.setBoard(text(b.get("board")));
    if (b.containsKey("class_name")) s.setClassName(text(b.get("class_name")));
    if (b.containsKey("subject_name")) s.setSubjectName(text(b.get("subject_name")));
    if (b.containsKey("stream")) s.setStream(text(b.get("stream")));
    if (b.containsKey("language")) s.setLanguage(text(b.get("language")));
    if (b.containsKey("description")) s.setDescription(text(b.get("description")));
    if (b.containsKey("learning_objectives"))
      s.setLearningObjectives(text(b.get("learning_objectives")));
  }

  private Map<String, Object> view(Syllabus s) {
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
    return Map.ofEntries(
        Map.entry("id", i.getId()),
        Map.entry("syllabus_id", i.getSyllabusId()),
        Map.entry("parent_id", Objects.requireNonNullElse(i.getParentId(), 0)),
        Map.entry("item_type", i.getItemType()),
        Map.entry("title", i.getTitle()),
        Map.entry("description", Objects.toString(i.getDescription(), "")),
        Map.entry("learning_objectives", Objects.toString(i.getLearningObjectives(), "")),
        Map.entry("learning_outcomes", Objects.toString(i.getLearningOutcomes(), "")),
        Map.entry("estimated_minutes", Objects.requireNonNullElse(i.getEstimatedMinutes(), 0)),
        Map.entry("sort_order", i.getSortOrder()),
        Map.entry("status", i.getStatus()));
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

  private String text(Object v) {
    return v == null ? null : String.valueOf(v);
  }

  private String required(Map<String, Object> b, String k) {
    String x = text(b.get(k));
    if (x == null || x.isBlank()) throw new IllegalArgumentException(k + " is required");
    return x.trim();
  }
}
