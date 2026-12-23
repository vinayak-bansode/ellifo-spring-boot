package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.LessonPlanCoverageQueryDto;
import com.ellifo.backend.dto.LessonPlanListQueryDto;
import com.ellifo.backend.dto.LessonPlanRequestDto;
import com.ellifo.backend.constants.LessonPlanAttachmentType;
import com.ellifo.backend.constants.LessonPlanCoverageStatus;
import com.ellifo.backend.constants.LessonPlanNoteVisibility;
import com.ellifo.backend.constants.LessonPlanReferenceType;
import com.ellifo.backend.constants.LessonPlanSourceType;
import com.ellifo.backend.constants.LessonPlanStatus;
import com.ellifo.backend.constants.LessonPlanVisibility;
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
  public ApiResponseDto<?> list(LessonPlanListQueryDto q) {
    String statusValue = java.util.Objects.toString(q.getStatus(), null);
    LessonPlanStatus status = statusValue == null || "ALL".equalsIgnoreCase(statusValue)
        ? null : LessonPlanStatus.valueOf(statusValue.toUpperCase(Locale.ROOT));
    int page = q.getPage(), limit = q.getLimit();
    LocalDate from = q.getStartDate() != null ? q.getStartDate() : q.getFromDate();
    LocalDate to = q.getEndDate() != null ? q.getEndDate() : q.getToDate();
    var rows = plans.findFilteredByOrganization(current.organizationId(), status, q.getStandardId(),
        q.getSubjectId(), q.getTeacherId(), from, to, q.getSearch(),
        org.springframework.data.domain.PageRequest.of(page - 1, limit));
    List<Map<String, Object>> data = lessonPlanListResponses(rows.getContent());
    return ApiResponseDto.success(data)
        .withExtra(
            "pagination",
            Map.of(
                "total",
                rows.getTotalElements(),
                "page",
                page,
                "limit",
                limit,
                "totalPages",
                rows.getTotalPages()));
  }

  @Transactional
  public ApiResponseDto<?> create(LessonPlanRequestDto b) {
    User u = current.requireUser(current.userId());
    LessonPlan p = new LessonPlan();
    p.setOrganizationId(current.organizationId());
    p.setAcademicYearId(current.academicYearId());
    p.setTeacherId(u.getId());
    p.setCreatedBy(u.getId());
    applyLessonPlanRequest(p, b, true);
    plans.save(p);
    replaceItems(p, b.getItems());
    saveAttachments(p, b.getAttachments());
    saveReferences(p, b.getReferences());
    saveNotes(p, b.getNotes());
    return ApiResponseDto.success("Lesson plan created successfully", toLessonPlanResponse(p, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(toLessonPlanResponse(requireLessonPlan(id), true));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, LessonPlanRequestDto b) {
    LessonPlan p = requireLessonPlan(id);
    checkOwner(p);
    if (!"DRAFT".equals(p.getStatus()))
      throw new IllegalArgumentException("Only draft lesson plans can be edited");
    applyLessonPlanRequest(p, b, false);
    p.setUpdatedBy(current.userId());
    p.setConcurrencyStamp(p.getConcurrencyStamp() + 1);
    p.setUpdatedAt(Instant.now());
    plans.save(p);
    // Child records can hold lesson_plan_item_id references. Remove/recreate
    // those dependants before replacing the item rows to avoid FK conflicts.
    if (b.getAttachments() != null) saveAttachments(p, b.getAttachments());
    if (b.getReferences() != null) saveReferences(p, b.getReferences());
    if (b.getNotes() != null) saveNotes(p, b.getNotes());
    if (b.getItems() != null) replaceItems(p, b.getItems());
    return ApiResponseDto.success("Lesson plan updated successfully", toLessonPlanResponse(p, true));
  }

  @Transactional
  public ApiResponseDto<?> changeStatus(Integer id, String status) {
    LessonPlan p = requireLessonPlan(id);
    checkOwner(p);
    LessonPlanStatus nextStatus = LessonPlanStatus.valueOf(status);
    if (nextStatus == LessonPlanStatus.PUBLISHED) {
      if (p.getStatus() != LessonPlanStatus.DRAFT)
        throw new IllegalArgumentException("Only draft lesson plans can be published");
      p.setPublishedBy(current.userId());
      p.setPublishedAt(Instant.now());
    } else {
      if (p.getStatus() != LessonPlanStatus.PUBLISHED)
        throw new IllegalArgumentException("Only published lesson plans can be completed");
      p.setCompletedBy(current.userId());
      p.setCompletedAt(Instant.now());
    }
    p.setStatus(nextStatus);
    p.setConcurrencyStamp(p.getConcurrencyStamp() + 1);
    p.setUpdatedAt(Instant.now());
    plans.save(p);
    return ApiResponseDto.success("Lesson plan status updated", toLessonPlanResponse(p, true));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    LessonPlan p = requireLessonPlan(id);
    checkOwner(p);
    if (p.getStatus() != LessonPlanStatus.DRAFT)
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
  public ApiResponseDto<?> coverage(
      Integer id, Integer itemId, LessonPlanRequestDto.LessonPlanCoverageRequestDto b) {
    LessonPlan p = requireLessonPlan(id);
    checkOwner(p);
    LessonPlanItem i =
        items
            .findByIdAndOrganizationIdAndLessonPlanId(itemId, current.organizationId(), id)
            .orElseThrow(() -> new IllegalArgumentException("Lesson plan item not found"));
    i.setCoverageStatus(b.getCoverageStatus() == null
        ? LessonPlanCoverageStatus.IN_PROGRESS : b.getCoverageStatus());
    i.setCoveredMinutes(b.getCoveredMinutes());
    i.setCoverageNotes(b.getCoverageNotes());
    i.setCoveredAt(Instant.now());
    i.setUpdatedBy(current.userId());
    items.save(i);
    return ApiResponseDto.success("Teaching coverage recorded successfully", toLessonPlanResponse(p, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> coverageSummary(LessonPlanCoverageQueryDto q) {
    List<LessonPlan> rows =
        plans.findAllByOrganizationIdOrderByPlannedDateDesc(current.organizationId());
    List<LessonPlanItem> allItems = rows.isEmpty()
        ? List.of()
        : items.findAllByOrganizationIdAndLessonPlanIdInOrderBySortOrder(
            current.organizationId(), rows.stream().map(LessonPlan::getId).toList());
    if (q.getMappingId() != null) {
      Integer id = q.getMappingId();
      Set<Integer> matchingPlanIds = allItems.stream()
          .filter(item -> Objects.equals(item.getSyllabusMappingId(), id))
          .map(LessonPlanItem::getLessonPlanId)
          .collect(java.util.stream.Collectors.toSet());
      rows = rows.stream().filter(plan -> matchingPlanIds.contains(plan.getId())).toList();
      allItems = allItems.stream()
          .filter(item -> matchingPlanIds.contains(item.getLessonPlanId()))
          .toList();
    }
    Map<Integer, List<LessonPlanItem>> itemsByPlan = allItems.stream()
        .collect(java.util.stream.Collectors.groupingBy(LessonPlanItem::getLessonPlanId));
    long total = allItems.size();
    long covered = allItems.stream()
        .filter(item -> LessonPlanCoverageStatus.FULLY_COVERED == item.getCoverageStatus())
        .count();
    List<Map<String, Object>> result = fullLessonPlanResponses(rows, itemsByPlan);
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

  private LessonPlan requireLessonPlan(Integer id) {
    return plans
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Lesson plan not found"));
  }

  private void checkOwner(LessonPlan p) {
    if (!"ADMIN".equals(current.role()) && !p.getTeacherId().equals(current.userId()))
      throw new org.springframework.security.access.AccessDeniedException("Access denied");
  }

  private void applyLessonPlanRequest(LessonPlan p, LessonPlanRequestDto b, boolean create) {
    if (b.getStandardId() != null) {
      int id = b.getStandardId();
      standards
          .findByIdAndOrganization_Id(id, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Standard not found"));
      p.setStandardId(id);
    }
    if (b.getSubjectId() != null) p.setSubjectId(b.getSubjectId());
    if (b.getSectionId() != null) p.setSectionId(b.getSectionId());
    if (b.getTimetableId() != null) p.setTimetableId(b.getTimetableId());
    if (b.getTitle() != null) p.setTitle(b.getTitle());
    if (b.getPlannedDate() != null) p.setPlannedDate(b.getPlannedDate());
    if (b.getDescription() != null) p.setDescription(b.getDescription());
    if (b.getLearningObjectives() != null) p.setLearningObjectives(b.getLearningObjectives());
    if (b.getLearningOutcomes() != null) p.setLearningOutcomes(b.getLearningOutcomes());
    if (b.getPlannedDurationMinutes() != null)
      p.setPlannedDurationMinutes(b.getPlannedDurationMinutes());
    if (b.getStartTime() != null) p.setStartTime(b.getStartTime());
    if (b.getEndTime() != null) p.setEndTime(b.getEndTime());
    if (create) {
      p.setStatus(LessonPlanStatus.DRAFT);
      p.setCreatedAt(Instant.now());
    }
    p.setUpdatedAt(Instant.now());
  }

  private void replaceItems(
      LessonPlan p, List<LessonPlanRequestDto.LessonPlanItemRequestDto> list) {
    if (list == null) return;
    items.deleteAll(
        items.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            current.organizationId(), p.getId()));
    List<LessonPlanItem> pending = new ArrayList<>();
    for (int x = 0; x < list.size(); x++) {
      LessonPlanRequestDto.LessonPlanItemRequestDto b = list.get(x);
      LessonPlanItem i = new LessonPlanItem();
      i.setOrganizationId(current.organizationId());
      i.setLessonPlanId(p.getId());
      i.setSourceType(b.getSourceType());
      i.setSyllabusMappingId(b.getSyllabusMappingId());
      i.setSyllabusItemId(b.getSyllabusItemId());
      i.setParentId(b.getParentId());
      i.setItemType(b.getItemType());
      i.setTitle(b.getTitle());
      i.setDescription(b.getDescription());
      i.setBodyHtml(b.getBodyHtml());
      i.setLearningObjectives(b.getLearningObjectives());
      i.setLearningOutcomes(b.getLearningOutcomes());
      i.setPlannedMinutes(b.getPlannedMinutes());
      i.setSortOrder(b.getSortOrder() == null ? x : b.getSortOrder());
      i.setTeacherNotes(b.getTeacherNotes());
      i.setCreatedAt(Instant.now());
      pending.add(i);
    }
    items.saveAll(pending);
  }

  private void saveAttachments(
      LessonPlan p, List<LessonPlanRequestDto.LessonPlanAttachmentRequestDto> list) {
    if (list == null) return;
    attachments.deleteAll(
        attachments.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            p.getOrganizationId(), p.getId()));
    List<LessonPlanAttachment> pending = new ArrayList<>();
    for (LessonPlanRequestDto.LessonPlanAttachmentRequestDto b : list) {
      LessonPlanAttachment a = new LessonPlanAttachment();
      a.setOrganizationId(current.organizationId());
      a.setLessonPlanId(p.getId());
      a.setLessonPlanItemId(b.getLessonPlanItemId());
      a.setAttachmentType(b.getAttachmentType());
      a.setPurpose(b.getPurpose());
      a.setTitle(b.getTitle());
      a.setBodyHtml(b.getBodyHtml());
      a.setDescription(b.getDescription());
      a.setUrl(b.getUrl());
      a.setFileKey(b.getFileKey());
      a.setFileName(b.getFileName());
      a.setFileType(b.getFileType());
      a.setFileSize(b.getFileSize());
      a.setVisibility(b.getVisibility());
      a.setSortOrder(b.getSortOrder() == null ? 0 : b.getSortOrder());
      a.setCreatedBy(current.userId());
      a.setCreatedAt(Instant.now());
      pending.add(a);
    }
    attachments.saveAll(pending);
  }

  private void saveReferences(
      LessonPlan p, List<LessonPlanRequestDto.LessonPlanReferenceRequestDto> list) {
    if (list == null) return;
    references.deleteAll(
        references.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
            p.getOrganizationId(), p.getId()));
    List<LessonPlanReference> pending = new ArrayList<>();
    for (LessonPlanRequestDto.LessonPlanReferenceRequestDto b : list) {
      LessonPlanReference x = new LessonPlanReference();
      x.setOrganizationId(current.organizationId());
      x.setLessonPlanId(p.getId());
      x.setLessonPlanItemId(b.getLessonPlanItemId());
      x.setReferenceType(b.getReferenceType());
      x.setTitle(b.getTitle());
      x.setDescription(b.getDescription());
      x.setUrl(b.getUrl());
      x.setBookTitle(b.getBookTitle());
      x.setAuthor(b.getAuthor());
      x.setEdition(b.getEdition());
      x.setChapterOrPageRange(b.getChapterOrPageRange());
      x.setSyllabusMappingId(b.getSyllabusMappingId());
      x.setSyllabusItemId(b.getSyllabusItemId());
      x.setSortOrder(b.getSortOrder() == null ? 0 : b.getSortOrder());
      x.setVisibility(b.getVisibility());
      x.setCreatedBy(current.userId());
      x.setCreatedAt(Instant.now());
      pending.add(x);
    }
    references.saveAll(pending);
  }

  private void saveNotes(LessonPlan p, List<LessonPlanRequestDto.LessonPlanNoteRequestDto> list) {
    if (list == null) return;
    notes.deleteAll(
        notes.findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(
            p.getOrganizationId(), p.getId()));
    List<LessonPlanNote> pending = new ArrayList<>();
    for (LessonPlanRequestDto.LessonPlanNoteRequestDto b : list) {
      LessonPlanNote x = new LessonPlanNote();
      x.setOrganizationId(current.organizationId());
      x.setLessonPlanId(p.getId());
      x.setLessonPlanItemId(b.getLessonPlanItemId());
      x.setContent(b.getContent());
      x.setVisibility(b.getVisibility());
      x.setCreatedBy(current.userId());
      x.setCreatedAt(Instant.now());
      pending.add(x);
    }
    notes.saveAll(pending);
  }

  private Map<String, Object> toLessonPlanResponse(LessonPlan p, boolean full) {
    Map<String, Object> m = new LinkedHashMap<>();
    addLessonPlanFields(m, p);
    addLessonPlanRelatedNames(m, p);
    if (full) addLessonPlanDetails(m, p);
    return m;
  }

  /** Resolves related entities and child collections with a fixed number of batched reads. */
  private List<Map<String, Object>> fullLessonPlanResponses(
      List<LessonPlan> lessonPlans, Map<Integer, List<LessonPlanItem>> preloadedItems) {
    if (lessonPlans.isEmpty()) return List.of();
    Integer organizationId = current.organizationId();
    List<Integer> planIds = lessonPlans.stream().map(LessonPlan::getId).toList();
    RelatedLessonPlanEntities related = loadRelatedLessonPlanEntities(lessonPlans);
    Map<Integer, List<LessonPlanItem>> itemsByPlan = preloadedItems == null
        ? groupByPlan(items.findAllByOrganizationIdAndLessonPlanIdInOrderBySortOrder(
            organizationId, planIds), LessonPlanItem::getLessonPlanId)
        : preloadedItems;
    Map<Integer, List<LessonPlanAttachment>> attachmentsByPlan = groupByPlan(
        attachments.findAllByOrganizationIdAndLessonPlanIdInOrderBySortOrder(organizationId, planIds),
        LessonPlanAttachment::getLessonPlanId);
    Map<Integer, List<LessonPlanReference>> referencesByPlan = groupByPlan(
        references.findAllByOrganizationIdAndLessonPlanIdInOrderBySortOrder(organizationId, planIds),
        LessonPlanReference::getLessonPlanId);
    Map<Integer, List<LessonPlanNote>> notesByPlan = groupByPlan(
        notes.findAllByOrganizationIdAndLessonPlanIdInOrderByCreatedAt(organizationId, planIds),
        LessonPlanNote::getLessonPlanId);
    return lessonPlans.stream()
        .map(plan -> toFullLessonPlanResponse(
            plan,
            related.standards().get(plan.getStandardId()),
            related.subjects().get(plan.getSubjectId()),
            related.teachers().get(plan.getTeacherId()),
            itemsByPlan.getOrDefault(plan.getId(), List.of()),
            attachmentsByPlan.getOrDefault(plan.getId(), List.of()),
            referencesByPlan.getOrDefault(plan.getId(), List.of()),
            notesByPlan.getOrDefault(plan.getId(), List.of())))
        .toList();
  }

  private List<Map<String, Object>> lessonPlanListResponses(List<LessonPlan> lessonPlans) {
    if (lessonPlans.isEmpty()) return List.of();
    RelatedLessonPlanEntities related = loadRelatedLessonPlanEntities(lessonPlans);
    return lessonPlans.stream()
        .map(
            plan -> {
              Map<String, Object> response = new LinkedHashMap<>();
              addLessonPlanFields(response, plan);
              addLessonPlanRelatedNames(
                  response,
                  related.standards().get(plan.getStandardId()),
                  related.subjects().get(plan.getSubjectId()),
                  related.teachers().get(plan.getTeacherId()));
              return response;
            })
        .toList();
  }

  private RelatedLessonPlanEntities loadRelatedLessonPlanEntities(List<LessonPlan> lessonPlans) {
    Integer organizationId = current.organizationId();
    List<Integer> standardIds = lessonPlans.stream().map(LessonPlan::getStandardId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> subjectIds = lessonPlans.stream().map(LessonPlan::getSubjectId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> teacherIds = lessonPlans.stream().map(LessonPlan::getTeacherId)
        .filter(Objects::nonNull).distinct().toList();
    Map<Integer, Standard> standardById = standards.findAllByOrganization_IdAndIdIn(
        organizationId, standardIds).stream().collect(
            java.util.stream.Collectors.toMap(Standard::getId, standard -> standard));
    Map<Integer, Subject> subjectById = subjects.findAllByOrganization_IdAndIdIn(
        organizationId, subjectIds).stream().collect(
            java.util.stream.Collectors.toMap(Subject::getId, subject -> subject));
    Map<Integer, User> teacherById = users.findAllByOrganization_IdAndIdIn(
        organizationId, teacherIds).stream().collect(
            java.util.stream.Collectors.toMap(User::getId, teacher -> teacher));
    return new RelatedLessonPlanEntities(standardById, subjectById, teacherById);
  }

  private record RelatedLessonPlanEntities(
      Map<Integer, Standard> standards,
      Map<Integer, Subject> subjects,
      Map<Integer, User> teachers) {}

  private <T> Map<Integer, List<T>> groupByPlan(
      List<T> rows, java.util.function.Function<T, Integer> planId) {
    return rows.stream().collect(java.util.stream.Collectors.groupingBy(planId));
  }

  private Map<String, Object> toFullLessonPlanResponse(
      LessonPlan plan,
      Standard standard,
      Subject subject,
      User teacher,
      List<LessonPlanItem> planItems,
      List<LessonPlanAttachment> planAttachments,
      List<LessonPlanReference> planReferences,
      List<LessonPlanNote> planNotes) {
    Map<String, Object> response = new LinkedHashMap<>();
    addLessonPlanFields(response, plan);
    addLessonPlanRelatedNames(response, standard, subject, teacher);
    addLessonPlanDetails(response, planItems, planAttachments, planReferences, planNotes);
    return response;
  }

  /** Adds the lesson plan's stored identifiers, content, lifecycle state, and timestamps. */
  private void addLessonPlanFields(Map<String, Object> response, LessonPlan p) {
    response.put("id", p.getId());
    response.put("organization_id", p.getOrganizationId());
    response.put("academic_year_id", p.getAcademicYearId());
    response.put("standard_id", p.getStandardId());
    response.put("section_id", p.getSectionId());
    response.put("subject_id", p.getSubjectId());
    response.put("teacher_id", p.getTeacherId());
    response.put("timetable_id", p.getTimetableId());
    response.put("title", p.getTitle());
    response.put("description", p.getDescription());
    response.put("learning_objectives", p.getLearningObjectives());
    response.put("learning_outcomes", p.getLearningOutcomes());
    response.put("planned_date", p.getPlannedDate());
    response.put("start_time", p.getStartTime());
    response.put("end_time", p.getEndTime());
    response.put("planned_duration_minutes", p.getPlannedDurationMinutes());
    response.put("status", p.getStatus());
    response.put("published_at", p.getPublishedAt());
    response.put("published_by", p.getPublishedBy());
    response.put("completed_at", p.getCompletedAt());
    response.put("completed_by", p.getCompletedBy());
    response.put("concurrency_stamp", p.getConcurrencyStamp());
    response.put("created_at", p.getCreatedAt());
    response.put("updated_at", p.getUpdatedAt());
  }

  /** Adds the class, subject, and teacher display objects while preserving their nullable fields. */
  private void addLessonPlanRelatedNames(Map<String, Object> response, LessonPlan p) {
    Standard standard = standards.findByIdAndOrganization_Id(p.getStandardId(), p.getOrganizationId())
        .orElse(null);
    Subject subject = p.getSubjectId() == null ? null
        : subjects.findByIdAndOrganization_Id(p.getSubjectId(), p.getOrganizationId()).orElse(null);
    User teacher = users.findByIdAndOrganization_Id(p.getTeacherId(), p.getOrganizationId()).orElse(null);
    addLessonPlanRelatedNames(response, standard, subject, teacher);
  }

  private void addLessonPlanRelatedNames(
      Map<String, Object> response, Standard standard, Subject subject, User teacher) {
    if (standard != null) {
      Map<String, Object> standardData = new LinkedHashMap<>();
      standardData.put("id", standard.getId());
      standardData.put("class_name", standard.getClassName());
      standardData.put("section", standard.getSection());
      response.put("Standard", standardData);
    }
    if (subject != null) {
      Map<String, Object> subjectData = new LinkedHashMap<>();
      subjectData.put("id", subject.getId());
      subjectData.put("name", subject.getName());
      response.put("Subject", subjectData);
    }
    if (teacher != null) {
      Map<String, Object> teacherData = new LinkedHashMap<>();
      teacherData.put("id", teacher.getId());
      teacherData.put("first_name", teacher.getFirstName());
      teacherData.put("last_name", teacher.getLastName());
      response.put("Teacher", teacherData);
    }
  }

  /** Loads the ordered child resources for a full lesson plan response. */
  private void addLessonPlanDetails(Map<String, Object> response, LessonPlan p) {
    addLessonPlanDetails(
        response,
        items.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(p.getOrganizationId(), p.getId()),
        attachments.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(p.getOrganizationId(), p.getId()),
        references.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(p.getOrganizationId(), p.getId()),
        notes.findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(p.getOrganizationId(), p.getId()));
  }

  private void addLessonPlanDetails(
      Map<String, Object> response,
      List<LessonPlanItem> planItems,
      List<LessonPlanAttachment> planAttachments,
      List<LessonPlanReference> planReferences,
      List<LessonPlanNote> planNotes) {
    response.put("items", planItems.stream().map(this::itemView).toList());
    response.put("attachments", planAttachments.stream().map(this::attachmentView).toList());
    response.put("references", planReferences.stream().map(this::referenceView).toList());
    response.put("notes", planNotes.stream().map(this::noteView).toList());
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

}
