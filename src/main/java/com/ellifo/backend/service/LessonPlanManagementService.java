package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class LessonPlanManagementService {
  private final LessonPlanRepository plans;
  private final LessonPlanItemRepository items;
  private final LessonPlanAttachmentRepository attachments;
  private final LessonPlanReferenceRepository references;
  private final LessonPlanNoteRepository notes;
  private final CurrentUserService current;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final UserRepository users;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> q) {
    List<LessonPlan> rows =
        plans.findAllByOrganizationIdOrderByPlannedDateDesc(current.organizationId());
    if (q.get("status") != null)
      rows = rows.stream().filter(p -> q.get("status").equalsIgnoreCase(p.getStatus())).toList();
    if (q.get("standard_id") != null)
      rows =
          rows.stream()
              .filter(p -> p.getStandardId().equals(Integer.valueOf(q.get("standard_id"))))
              .toList();
    if (q.get("subject_id") != null)
      rows =
          rows.stream()
              .filter(p -> Objects.equals(p.getSubjectId(), Integer.valueOf(q.get("subject_id"))))
              .toList();
    if (q.get("teacher_id") != null)
      rows =
          rows.stream()
              .filter(p -> p.getTeacherId().equals(Integer.valueOf(q.get("teacher_id"))))
              .toList();
    String from = q.getOrDefault("start_date", q.get("from_date")),
        to = q.getOrDefault("end_date", q.get("to_date"));
    if (from != null)
      rows =
          rows.stream().filter(p -> !p.getPlannedDate().isBefore(LocalDate.parse(from))).toList();
    if (to != null)
      rows = rows.stream().filter(p -> !p.getPlannedDate().isAfter(LocalDate.parse(to))).toList();
    if (q.get("search") != null) {
      String term = q.get("search").toLowerCase();
      rows =
          rows.stream()
              .filter(
                  p ->
                      p.getTitle().toLowerCase().contains(term)
                          || Objects.toString(p.getDescription(), "").toLowerCase().contains(term))
              .toList();
    }
    int total = rows.size(),
        page = q.get("page") == null ? 1 : Integer.parseInt(q.get("page")),
        limit = q.get("limit") == null ? 20 : Integer.parseInt(q.get("limit"));
    if (page < 1 || limit < 1) throw new IllegalArgumentException("Invalid pagination");
    int fromIndex = Math.min((page - 1) * limit, total),
        toIndex = Math.min(fromIndex + limit, total);
    List<Map<String, Object>> data =
        rows.subList(fromIndex, toIndex).stream().map(p -> view(p, false)).toList();
    return ApiResponseDto.success(data)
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
  public ApiResponseDto<?> create(Map<String, Object> b) {
    User u = current.requireUser(current.userId());
    LessonPlan p = new LessonPlan();
    p.setOrganizationId(current.organizationId());
    p.setAcademicYearId(u.getOrganization().getCurrentAcademicYear().getId());
    p.setTeacherId(u.getId());
    p.setCreatedBy(u.getId());
    apply(p, b, true);
    plans.save(p);
    replaceItems(p, b.get("items"));
    saveAttachments(p, b.get("attachments"));
    saveReferences(p, b.get("references"));
    saveNotes(p, b.get("notes"));
    return ApiResponseDto.success("Lesson plan created successfully", view(p, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(view(find(id), true));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> b) {
    LessonPlan p = find(id);
    checkOwner(p);
    if (!"DRAFT".equals(p.getStatus()))
      throw new IllegalArgumentException("Only draft lesson plans can be edited");
    apply(p, b, false);
    p.setUpdatedBy(current.userId());
    p.setConcurrencyStamp(p.getConcurrencyStamp() + 1);
    p.setUpdatedAt(Instant.now());
    plans.save(p);
    if (b.containsKey("items")) replaceItems(p, b.get("items"));
    if (b.containsKey("attachments")) saveAttachments(p, b.get("attachments"));
    if (b.containsKey("references")) saveReferences(p, b.get("references"));
    if (b.containsKey("notes")) saveNotes(p, b.get("notes"));
    return ApiResponseDto.success("Lesson plan updated successfully", view(p, true));
  }

  @Transactional
  public ApiResponseDto<?> changeStatus(Integer id, String status) {
    LessonPlan p = find(id);
    checkOwner(p);
    if ("PUBLISHED".equals(status)) {
      if (!"DRAFT".equals(p.getStatus()))
        throw new IllegalArgumentException("Only draft lesson plans can be published");
      p.setPublishedBy(current.userId());
      p.setPublishedAt(Instant.now());
    } else {
      if (!"PUBLISHED".equals(p.getStatus()))
        throw new IllegalArgumentException("Only published lesson plans can be completed");
      p.setCompletedBy(current.userId());
      p.setCompletedAt(Instant.now());
    }
    p.setStatus(status);
    p.setConcurrencyStamp(p.getConcurrencyStamp() + 1);
    p.setUpdatedAt(Instant.now());
    plans.save(p);
    return ApiResponseDto.success("Lesson plan status updated", view(p, true));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    LessonPlan p = find(id);
    checkOwner(p);
    if (!"DRAFT".equals(p.getStatus()))
      throw new IllegalArgumentException("Only draft lesson plans can be deleted");
    items.deleteAll(
        items.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(current.organizationId(), id));
    attachments.deleteAll(
        attachments.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            current.organizationId(), id));
    references.deleteAll(
        references.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            current.organizationId(), id));
    notes.deleteAll(
        notes.findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(current.organizationId(), id));
    plans.delete(p);
    return ApiResponseDto.success("Lesson plan deleted successfully", null);
  }

  @Transactional
  public ApiResponseDto<?> coverage(Integer id, Integer itemId, Map<String, Object> b) {
    LessonPlan p = find(id);
    checkOwner(p);
    LessonPlanItem i =
        items
            .findByIdAndOrganizationIdAndLessonPlanId(itemId, current.organizationId(), id)
            .orElseThrow(() -> new IllegalArgumentException("Lesson plan item not found"));
    String status = str(b.getOrDefault("coverage_status", "IN_PROGRESS"));
    if (!Set.of("NOT_STARTED", "IN_PROGRESS", "PARTIALLY_COVERED", "FULLY_COVERED")
        .contains(status)) throw new IllegalArgumentException("Invalid coverage status");
    i.setCoverageStatus(status);
    i.setCoveredMinutes(num(b.get("covered_minutes")));
    i.setCoverageNotes(str(b.get("coverage_notes")));
    i.setCoveredAt(Instant.now());
    i.setUpdatedBy(current.userId());
    items.save(i);
    return ApiResponseDto.success("Teaching coverage recorded successfully", view(p, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> coverageSummary(Map<String, String> q) {
    List<LessonPlan> rows =
        plans.findAllByOrganizationIdOrderByPlannedDateDesc(current.organizationId());
    if (q.get("mapping_id") != null) {
      Integer id = Integer.valueOf(q.get("mapping_id"));
      rows =
          rows.stream()
              .filter(
                  p ->
                      items
                          .findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
                              current.organizationId(), p.getId())
                          .stream()
                          .anyMatch(i -> Objects.equals(i.getSyllabusMappingId(), id)))
              .toList();
    }
    long total = 0, covered = 0;
    List<Map<String, Object>> result = new ArrayList<>();
    for (LessonPlan p : rows) {
      List<LessonPlanItem> its =
          items.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
              current.organizationId(), p.getId());
      total += its.size();
      covered += its.stream().filter(i -> "FULLY_COVERED".equals(i.getCoverageStatus())).count();
      result.add(view(p, true));
    }
    return ApiResponseDto.success(
        Map.of("plans", result, "total_items", total, "covered_items", covered));
  }

  @Transactional
  public ApiResponseDto<?> upload(MultipartFile file) {
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("No file uploaded");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("The file is larger than 25 MB");
    String original = Objects.requireNonNullElse(file.getOriginalFilename(), "attachment");
    String key = UUID.randomUUID() + "-" + Path.of(original).getFileName();
    Path root =
        Path.of("uploads", "lesson-plans", String.valueOf(current.organizationId()))
            .toAbsolutePath()
            .normalize();
    try {
      Files.createDirectories(root);
      file.transferTo(root.resolve(key));
    } catch (IOException e) {
      throw new IllegalStateException("Upload failed", e);
    }
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("file_key", key);
    data.put("file_name", original);
    data.put(
        "file_type", Objects.requireNonNullElse(file.getContentType(), "application/octet-stream"));
    data.put("file_size", file.getSize());
    return ApiResponseDto.success("File uploaded successfully", data);
  }

  public ResponseEntity<Resource> file(Integer id, Integer attachmentId) {
    LessonPlanAttachment a =
        attachments
            .findByIdAndOrganizationIdAndLessonPlanId(attachmentId, current.organizationId(), id)
            .orElseThrow(() -> new IllegalArgumentException("Attachment not found"));
    if (a.getFileKey() == null) throw new IllegalArgumentException("Attachment file not found");
    Path root =
        Path.of("uploads", "lesson-plans", String.valueOf(current.organizationId()))
            .toAbsolutePath()
            .normalize();
    Path path = root.resolve(a.getFileKey()).normalize();
    if (!path.startsWith(root) || !Files.isRegularFile(path))
      throw new IllegalArgumentException("Attachment file not found");
    return ResponseEntity.ok()
        .contentType(
            MediaType.parseMediaType(
                Objects.requireNonNullElse(a.getFileType(), "application/octet-stream")))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\""
                + Objects.requireNonNullElse(a.getFileName(), "attachment").replace("\"", "")
                + "\"")
        .body(new FileSystemResource(path));
  }

  private LessonPlan find(Integer id) {
    return plans
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Lesson plan not found"));
  }

  private void checkOwner(LessonPlan p) {
    if (!"ADMIN".equals(current.role()) && !p.getTeacherId().equals(current.userId()))
      throw new org.springframework.security.access.AccessDeniedException("Access denied");
  }

  private void apply(LessonPlan p, Map<String, Object> b, boolean create) {
    if (b.get("standard_id") != null) {
      int id = num(b.get("standard_id"));
      standards
          .findByIdAndOrganization_Id(id, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Standard not found"));
      p.setStandardId(id);
    }
    if (b.containsKey("subject_id")) p.setSubjectId(num(b.get("subject_id")));
    if (b.containsKey("section_id")) p.setSectionId(num(b.get("section_id")));
    if (b.containsKey("timetable_id")) p.setTimetableId(num(b.get("timetable_id")));
    if (b.get("title") != null) p.setTitle(str(b.get("title")));
    if (p.getTitle() == null || p.getTitle().isBlank())
      throw new IllegalArgumentException("Title is required");
    if (b.get("planned_date") != null)
      p.setPlannedDate(LocalDate.parse(str(b.get("planned_date"))));
    if (p.getPlannedDate() == null) throw new IllegalArgumentException("planned_date is required");
    if (b.containsKey("description")) p.setDescription(str(b.get("description")));
    if (b.containsKey("learning_objectives"))
      p.setLearningObjectives(str(b.get("learning_objectives")));
    if (b.containsKey("learning_outcomes")) p.setLearningOutcomes(str(b.get("learning_outcomes")));
    if (b.containsKey("planned_duration_minutes"))
      p.setPlannedDurationMinutes(num(b.get("planned_duration_minutes")));
    if (create) {
      p.setStatus("DRAFT");
      p.setCreatedAt(Instant.now());
    }
    p.setUpdatedAt(Instant.now());
  }

  private void replaceItems(LessonPlan p, Object raw) {
    if (!(raw instanceof List<?> list)) return;
    items.deleteAll(
        items.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            current.organizationId(), p.getId()));
    for (int x = 0; x < list.size(); x++) {
      if (!(list.get(x) instanceof Map<?, ?> b)) continue;
      LessonPlanItem i = new LessonPlanItem();
      i.setOrganizationId(current.organizationId());
      i.setLessonPlanId(p.getId());
      i.setSourceType(str((b.containsKey("source_type") ? b.get("source_type") : "CUSTOM")));
      i.setSyllabusMappingId(num(b.get("syllabus_mapping_id")));
      i.setSyllabusItemId(num(b.get("syllabus_item_id")));
      i.setParentId(num(b.get("parent_id")));
      i.setItemType(str((b.containsKey("item_type") ? b.get("item_type") : "TOPIC")));
      i.setTitle(Objects.toString(b.get("title"), "Untitled"));
      i.setDescription(str(b.get("description")));
      i.setBodyHtml(str(b.get("body_html")));
      i.setLearningObjectives(str(b.get("learning_objectives")));
      i.setLearningOutcomes(str(b.get("learning_outcomes")));
      i.setPlannedMinutes(num(b.get("planned_minutes")));
      i.setSortOrder(b.get("sort_order") == null ? x : num(b.get("sort_order")));
      i.setTeacherNotes(str(b.get("teacher_notes")));
      i.setCreatedAt(Instant.now());
      items.save(i);
    }
  }

  private void saveAttachments(LessonPlan p, Object raw) {
    if (!(raw instanceof List<?> list)) return;
    attachments.deleteAll(
        attachments.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            p.getOrganizationId(), p.getId()));
    for (Object value : list) {
      if (!(value instanceof Map<?, ?> b)) continue;
      LessonPlanAttachment a = new LessonPlanAttachment();
      a.setOrganizationId(current.organizationId());
      a.setLessonPlanId(p.getId());
      a.setLessonPlanItemId(num(b.get("lesson_plan_item_id")));
      a.setAttachmentType(Objects.toString(b.get("attachment_type"), "ATTACHMENT"));
      a.setPurpose(Objects.toString(b.get("purpose"), "ATTACHMENT"));
      a.setTitle(str(b.get("title")));
      a.setBodyHtml(str(b.get("body_html")));
      a.setDescription(str(b.get("description")));
      a.setUrl(str(b.get("url")));
      a.setFileKey(str(b.get("file_key")));
      a.setFileName(str(b.get("file_name")));
      a.setFileType(str(b.get("file_type")));
      a.setFileSize(num(b.get("file_size")));
      a.setVisibility(Objects.toString(b.get("visibility"), "EVERYONE"));
      a.setSortOrder(b.get("sort_order") == null ? 0 : num(b.get("sort_order")));
      a.setCreatedBy(current.userId());
      a.setCreatedAt(Instant.now());
      attachments.save(a);
    }
  }

  private void saveReferences(LessonPlan p, Object raw) {
    if (!(raw instanceof List<?> list)) return;
    references.deleteAll(
        references.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            p.getOrganizationId(), p.getId()));
    for (Object value : list) {
      if (!(value instanceof Map<?, ?> b)) continue;
      LessonPlanReference x = new LessonPlanReference();
      x.setOrganizationId(current.organizationId());
      x.setLessonPlanId(p.getId());
      x.setLessonPlanItemId(num(b.get("lesson_plan_item_id")));
      x.setReferenceType(Objects.toString(b.get("reference_type"), "OTHER"));
      x.setTitle(Objects.toString(b.get("title"), "Reference"));
      x.setDescription(str(b.get("description")));
      x.setUrl(str(b.get("url")));
      x.setBookTitle(str(b.get("book_title")));
      x.setAuthor(str(b.get("author")));
      x.setEdition(str(b.get("edition")));
      x.setChapterOrPageRange(str(b.get("chapter_or_page_range")));
      x.setSyllabusMappingId(num(b.get("syllabus_mapping_id")));
      x.setSyllabusItemId(num(b.get("syllabus_item_id")));
      x.setSortOrder(b.get("sort_order") == null ? 0 : num(b.get("sort_order")));
      x.setVisibility(Objects.toString(b.get("visibility"), "EVERYONE"));
      x.setCreatedBy(current.userId());
      x.setCreatedAt(Instant.now());
      references.save(x);
    }
  }

  private void saveNotes(LessonPlan p, Object raw) {
    if (!(raw instanceof List<?> list)) return;
    notes.deleteAll(
        notes.findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(
            p.getOrganizationId(), p.getId()));
    for (Object value : list) {
      if (!(value instanceof Map<?, ?> b)) continue;
      LessonPlanNote x = new LessonPlanNote();
      x.setOrganizationId(current.organizationId());
      x.setLessonPlanId(p.getId());
      x.setLessonPlanItemId(num(b.get("lesson_plan_item_id")));
      x.setContent(Objects.toString(b.get("content"), ""));
      x.setVisibility(Objects.toString(b.get("visibility"), "TEACHER_ONLY"));
      x.setCreatedBy(current.userId());
      x.setCreatedAt(Instant.now());
      notes.save(x);
    }
  }

  private Map<String, Object> view(LessonPlan p, boolean full) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.getId());
    m.put("organization_id", p.getOrganizationId());
    m.put("academic_year_id", p.getAcademicYearId());
    m.put("standard_id", p.getStandardId());
    m.put("section_id", p.getSectionId());
    m.put("subject_id", p.getSubjectId());
    m.put("teacher_id", p.getTeacherId());
    m.put("timetable_id", p.getTimetableId());
    m.put("title", p.getTitle());
    m.put("description", p.getDescription());
    m.put("learning_objectives", p.getLearningObjectives());
    m.put("learning_outcomes", p.getLearningOutcomes());
    m.put("planned_date", p.getPlannedDate());
    m.put("start_time", p.getStartTime());
    m.put("end_time", p.getEndTime());
    m.put("planned_duration_minutes", p.getPlannedDurationMinutes());
    m.put("status", p.getStatus());
    m.put("published_at", p.getPublishedAt());
    m.put("published_by", p.getPublishedBy());
    m.put("completed_at", p.getCompletedAt());
    m.put("completed_by", p.getCompletedBy());
    m.put("concurrency_stamp", p.getConcurrencyStamp());
    m.put("created_at", p.getCreatedAt());
    m.put("updated_at", p.getUpdatedAt());
    standards
        .findByIdAndOrganization_Id(p.getStandardId(), p.getOrganizationId())
        .ifPresent(
            s ->
                m.put(
                    "Standard",
                    Map.of(
                        "id",
                        s.getId(),
                        "class_name",
                        s.getClassName(),
                        "section",
                        Objects.toString(s.getSection(), ""))));
    if (p.getSubjectId() != null)
      subjects
          .findByIdAndOrganization_Id(p.getSubjectId(), p.getOrganizationId())
          .ifPresent(s -> m.put("Subject", Map.of("id", s.getId(), "name", s.getName())));
    users
        .findByIdAndOrganization_Id(p.getTeacherId(), p.getOrganizationId())
        .ifPresent(
            u ->
                m.put(
                    "Teacher",
                    Map.of(
                        "id",
                        u.getId(),
                        "first_name",
                        u.getFirstName(),
                        "last_name",
                        u.getLastName())));
    if (full) {
      m.put(
          "items",
          items
              .findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
                  p.getOrganizationId(), p.getId())
              .stream()
              .map(this::itemView)
              .toList());
      m.put(
          "attachments",
          attachments
              .findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
                  p.getOrganizationId(), p.getId())
              .stream()
              .map(this::attachmentView)
              .toList());
      m.put(
          "references",
          references
              .findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
                  p.getOrganizationId(), p.getId())
              .stream()
              .map(this::referenceView)
              .toList());
      m.put(
          "notes",
          notes
              .findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(
                  p.getOrganizationId(), p.getId())
              .stream()
              .map(this::noteView)
              .toList());
    }
    return m;
  }

  private Map<String, Object> itemView(LessonPlanItem i) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", i.getId());
    m.put("source_type", i.getSourceType());
    m.put("syllabus_mapping_id", i.getSyllabusMappingId());
    m.put("syllabus_item_id", i.getSyllabusItemId());
    m.put("parent_id", i.getParentId());
    m.put("item_type", i.getItemType());
    m.put("title", i.getTitle());
    m.put("description", i.getDescription());
    m.put("body_html", i.getBodyHtml());
    m.put("learning_objectives", i.getLearningObjectives());
    m.put("learning_outcomes", i.getLearningOutcomes());
    m.put("planned_minutes", i.getPlannedMinutes());
    m.put("sort_order", i.getSortOrder());
    m.put("teacher_notes", i.getTeacherNotes());
    m.put("coverage_status", i.getCoverageStatus());
    m.put("covered_minutes", i.getCoveredMinutes());
    m.put("covered_at", i.getCoveredAt());
    m.put("coverage_notes", i.getCoverageNotes());
    return m;
  }

  private Map<String, Object> attachmentView(LessonPlanAttachment a) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", a.getId());
    m.put("lesson_plan_id", a.getLessonPlanId());
    m.put("lesson_plan_item_id", a.getLessonPlanItemId());
    m.put("attachment_type", a.getAttachmentType());
    m.put("purpose", a.getPurpose());
    m.put("title", a.getTitle());
    m.put("body_html", a.getBodyHtml());
    m.put("description", a.getDescription());
    m.put("url", a.getUrl());
    m.put("file_key", a.getFileKey());
    m.put("file_name", a.getFileName());
    m.put("file_type", a.getFileType());
    m.put("file_size", a.getFileSize());
    m.put("sort_order", a.getSortOrder());
    return m;
  }

  private Map<String, Object> referenceView(LessonPlanReference x) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", x.getId());
    m.put("lesson_plan_id", x.getLessonPlanId());
    m.put("lesson_plan_item_id", x.getLessonPlanItemId());
    m.put("reference_type", x.getReferenceType());
    m.put("title", x.getTitle());
    m.put("description", x.getDescription());
    m.put("url", x.getUrl());
    m.put("book_title", x.getBookTitle());
    m.put("author", x.getAuthor());
    m.put("edition", x.getEdition());
    m.put("chapter_or_page_range", x.getChapterOrPageRange());
    m.put("syllabus_mapping_id", x.getSyllabusMappingId());
    m.put("syllabus_item_id", x.getSyllabusItemId());
    m.put("sort_order", x.getSortOrder());
    m.put("visibility", x.getVisibility());
    return m;
  }

  private Map<String, Object> noteView(LessonPlanNote x) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", x.getId());
    m.put("lesson_plan_id", x.getLessonPlanId());
    m.put("lesson_plan_item_id", x.getLessonPlanItemId());
    m.put("content", x.getContent());
    m.put("visibility", x.getVisibility());
    m.put("created_at", x.getCreatedAt());
    return m;
  }

  private Integer num(Object o) {
    try {
      return o == null ? null : Integer.valueOf(String.valueOf(o));
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid numeric value");
    }
  }

  private String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }
}
