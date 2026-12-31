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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class LessonPlanManagementService {
  @Value("${app.lesson-plan-upload-dir:uploads/lesson-plans}")
  private String uploadDirectory;
  private final LessonPlanRepository plans;
  private final LessonPlanItemRepository items;
  private final LessonPlanAttachmentRepository attachments;
  private final LessonPlanReferenceRepository references;
  private final LessonPlanNoteRepository notes;
  private final CurrentUserService current;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final UserRepository users;
  private final SyllabusMappingRepository syllabusMappings;
  private final SyllabusItemRepository syllabusItems;
  private final TimetableRepository timetables;
  private final AcademicYearRepository academicYears;
  private final SyllabusContentBlockRepository syllabusBlocks;
  private final SyllabusContentReferenceRepository contentReferences;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(LessonPlanListQueryDto q) {
    String statusValue = java.util.Objects.toString(q.getStatus(), null);
    LessonPlanStatus status = statusValue == null || "ALL".equalsIgnoreCase(statusValue)
        ? null : LessonPlanStatus.valueOf(statusValue.toUpperCase(Locale.ROOT));
    int page = Math.max(1, q.getPage());
    int limit = Math.min(100, Math.max(1, q.getLimit()));
    boolean studentOrParent = isStudentOrParent();
    List<Integer> accessibleStandards = current.accessibleStandardIds();
    if (accessibleStandards.isEmpty()) accessibleStandards = List.of(-1);
    LocalDate from = q.getStartDate() != null ? q.getStartDate() : q.getFromDate();
    LocalDate to = q.getEndDate() != null ? q.getEndDate() : q.getToDate();
    var rows = plans.findFilteredByOrganization(current.organizationId(), q.getAcademicYearId(), status, q.getStandardId(),
        studentOrParent, accessibleStandards, studentOrParent, q.getSubjectId(), q.getTeacherId(), q.getTimetableId(), from, to, q.getSearch(),
        org.springframework.data.domain.PageRequest.of(page - 1, limit));
    List<Map<String, Object>> data = lessonPlanListResponses(rows.getContent()).stream()
        .map(this::sanitizeForStudentOrParent).toList();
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
    Integer academicYearId = b.getAcademicYearId() == null ? null
        : academicYears.findByIdAndOrganization_Id(b.getAcademicYearId(), current.organizationId())
            .map(AcademicYear::getId).orElse(null);
    p.setAcademicYearId(academicYearId == null ? current.academicYearId() : academicYearId);
    p.setTeacherId(u.getId());
    p.setCreatedBy(u.getId());
    p.setConcurrencyStamp(1);
    applyLessonPlanRequest(p, b, true);
    if ("ADMIN".equals(current.role()) && b.getTeacherId() != null) {
      User selectedTeacher = users.findByIdAndOrganization_Id(b.getTeacherId(), current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
      p.setTeacherId(selectedTeacher.getId());
    }
    validateTimetableAssignment(p);
    plans.save(p);
    replaceItems(p, b.getItems());
    syncSyllabusReferences(p);
    saveAttachments(p, b.getAttachments());
    saveReferences(p, b.getReferences());
    saveNotes(p, b.getNotes());
    return ApiResponseDto.success("Lesson plan created successfully", toLessonPlanResponse(p, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    LessonPlan plan = requireLessonPlan(id);
    if (isStudentOrParent() && plan.getStatus() != LessonPlanStatus.PUBLISHED)
      throw new org.springframework.security.access.AccessDeniedException("Only published lesson plans are accessible");
    return ApiResponseDto.success(sanitizeForStudentOrParent(toLessonPlanResponse(plan, true)));
  }

  private boolean isStudentOrParent() {
    return "STUDENT".equals(current.role()) || "PARENT".equals(current.role());
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> sanitizeForStudentOrParent(Map<String, Object> response) {
    if (!isStudentOrParent()) return response;
    for (String key : List.of("notes", "attachments", "references")) {
      List<Map<String, Object>> rows = (List<Map<String, Object>>) response.getOrDefault(key, List.of());
      String visibleValue = "notes".equals(key) ? "STUDENT_PARENT" : "EVERYONE";
      response.put(key, rows.stream()
          .filter(row -> visibleValue.equals(Objects.toString(row.get("visibility"), ""))).toList());
    }
    List<Map<String, Object>> planItems = (List<Map<String, Object>>) response.getOrDefault("items", List.of());
    for (Map<String, Object> item : planItems) {
      item.remove("teacher_notes");
      for (String key : List.of("notes", "attachments", "references")) {
        List<Map<String, Object>> rows = (List<Map<String, Object>>) item.getOrDefault(key, List.of());
        String visibleValue = "notes".equals(key) ? "STUDENT_PARENT" : "EVERYONE";
        item.put(key, rows.stream()
            .filter(row -> visibleValue.equals(Objects.toString(row.get("visibility"), ""))).toList());
      }
    }
    return response;
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, LessonPlanRequestDto b) {
    LessonPlan p = requireLessonPlan(id);
    checkOwner(p);
    if (p.getStatus() != LessonPlanStatus.DRAFT)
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
    if (b.getItems() != null) {
      contentReferences.deleteAll(contentReferences.findAllByOrganizationIdAndReferrerTypeAndReferrerId(
          current.organizationId(), "LESSON_PLAN", p.getId()));
      replaceItems(p, b.getItems());
      syncSyllabusReferences(p);
    }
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
    contentReferences.deleteAll(contentReferences.findAllByOrganizationIdAndReferrerTypeAndReferrerId(
        current.organizationId(), "LESSON_PLAN", id));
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
    if (b.getCoveredMinutes() != null) i.setCoveredMinutes(b.getCoveredMinutes());
    if (b.getCoverageNotes() != null && !b.getCoverageNotes().isBlank()) i.setCoverageNotes(b.getCoverageNotes());
    i.setCoveredAt(b.getCoveredAt() == null ? Instant.now() : b.getCoveredAt());
    i.setUpdatedBy(current.userId());
    items.save(i);
    return ApiResponseDto.success("Teaching coverage recorded successfully", toLessonPlanResponse(p, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> coverageSummary(LessonPlanCoverageQueryDto q) {
    if (q.getMappingId() == null) throw new IllegalArgumentException("mapping_id is required");
    SyllabusMapping mapping = syllabusMappings.findByIdAndOrganizationId(q.getMappingId(), current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Syllabus mapping not found"));
    List<SyllabusItem> topicRows = syllabusItems.findAllByOrganizationIdAndSyllabusId(
        current.organizationId(), mapping.getSyllabusId()).stream()
        .filter(item -> "ACTIVE".equals(item.getStatus()))
        .filter(item -> "TOPIC".equals(item.getItemType()) || "CHAPTER".equals(item.getItemType())).toList();
    int totalTopics = topicRows.size();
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
    Map<Integer, LessonPlanCoverageStatus> statusBySyllabusItem = new HashMap<>();
    for (LessonPlanItem item : allItems) {
      if (!Objects.equals(item.getSyllabusMappingId(), q.getMappingId()) || item.getSyllabusItemId() == null) continue;
      LessonPlanCoverageStatus previous = statusBySyllabusItem.get(item.getSyllabusItemId());
      LessonPlanCoverageStatus next = item.getCoverageStatus();
      if (coverageRank(next) > coverageRank(previous)) statusBySyllabusItem.put(item.getSyllabusItemId(), next);
    }
    long fullyCovered = statusBySyllabusItem.values().stream().filter(s -> s == LessonPlanCoverageStatus.FULLY_COVERED).count();
    long partiallyCovered = statusBySyllabusItem.values().stream().filter(s -> s == LessonPlanCoverageStatus.PARTIALLY_COVERED).count();
    long inProgress = statusBySyllabusItem.values().stream().filter(s -> s == LessonPlanCoverageStatus.IN_PROGRESS).count();
    Map<String, Object> mappingView = new LinkedHashMap<>();
    mappingView.put("id", mapping.getId());
    standards.findByIdAndOrganization_Id(mapping.getStandardId(), current.organizationId()).ifPresent(s -> mappingView.put("standard", Map.of("id", s.getId(), "class_name", s.getClassName(), "section", Objects.toString(s.getSection(), ""), "stream", Objects.toString(s.getStream(), ""))));
    subjects.findByIdAndOrganization_Id(mapping.getSubjectId(), current.organizationId()).ifPresent(s -> mappingView.put("subject", Map.of("id", s.getId(), "name", s.getName())));
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("total_syllabus_topics", totalTopics);
    summary.put("fully_covered_topics", fullyCovered);
    summary.put("partially_covered_topics", partiallyCovered);
    summary.put("in_progress_topics", inProgress);
    summary.put("uncovered_topics", Math.max(0, totalTopics - fullyCovered - partiallyCovered - inProgress));
    summary.put("coverage_percentage", totalTopics == 0 ? 0 : Math.round((fullyCovered + partiallyCovered * 0.5) * 100.0 / totalTopics));
    return ApiResponseDto.success(Map.of("mapping", mappingView, "summary", summary));
  }

  private int coverageRank(LessonPlanCoverageStatus status) {
    if (status == null) return 0;
    return switch (status) {
      case IN_PROGRESS -> 1;
      case PARTIALLY_COVERED -> 2;
      case FULLY_COVERED -> 3;
      default -> 0;
    };
  }

  @Transactional
  public ApiResponseDto<?> upload(MultipartFile file) {
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("No file uploaded");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("The file is larger than 25 MB");
    String original = Objects.requireNonNullElse(file.getOriginalFilename(), "attachment");
    String key = UUID.randomUUID() + "-" + Path.of(original).getFileName();
    Path root =
        Path.of(uploadDirectory, String.valueOf(current.organizationId()))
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
    LessonPlan plan = requireLessonPlan(id);
    if (isStudentOrParent() && plan.getStatus() == LessonPlanStatus.DRAFT)
      throw new org.springframework.security.access.AccessDeniedException("Draft lesson plans are not accessible");
    LessonPlanAttachment a =
        attachments
            .findByIdAndOrganizationIdAndLessonPlanId(attachmentId, current.organizationId(), id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                HttpStatus.NOT_FOUND, "Attachment not found"));
    if (isStudentOrParent() && a.getVisibility() != LessonPlanVisibility.EVERYONE)
      throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment not found");
    if (a.getFileKey() == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment file not found");
    Path root =
        Path.of(uploadDirectory, String.valueOf(current.organizationId()))
            .toAbsolutePath()
            .normalize();
    Path path = root.resolve(a.getFileKey()).normalize();
    if (!path.startsWith(root) || !Files.isRegularFile(path))
      throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment file not found");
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
    LessonPlan plan = plans.findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Lesson plan not found"));
    if (isStudentOrParent() && (plan.getStatus() != LessonPlanStatus.PUBLISHED
        || !current.accessibleStandardIds().contains(plan.getStandardId()))) {
      throw new org.springframework.security.access.AccessDeniedException("Only published lesson plans for your class are accessible");
    }
    return plan;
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

  private void validateTimetableAssignment(LessonPlan plan) {
    if (plan.getTimetableId() == null) return;
    Timetable timetable = timetables.findById(plan.getTimetableId())
        .filter(row -> row.getOrganization().getId().equals(current.organizationId()))
        .orElseThrow(() -> new IllegalArgumentException("Selected timetable entry not found"));
    if (!timetable.getStandard().getId().equals(plan.getStandardId()))
      throw new IllegalArgumentException("Timetable entry does not match selected class/standard");
    if (plan.getSubjectId() != null && timetable.getSubject() != null
        && !timetable.getSubject().getId().equals(plan.getSubjectId()))
      throw new IllegalArgumentException("Timetable entry does not match selected subject");
    if ("TEACHER".equals(current.role()) && timetable.getUser() != null
        && !timetable.getUser().getId().equals(current.userId()))
      throw new org.springframework.security.access.AccessDeniedException(
          "You are not assigned to this timetable entry");
    if (plan.getStartTime() == null) plan.setStartTime(timetable.getStartTime());
    if (plan.getEndTime() == null) plan.setEndTime(timetable.getEndTime());
    if (plan.getPlannedDate() == null) plan.setPlannedDate(timetable.getSpecificDate() == null
        ? LocalDate.now() : timetable.getSpecificDate());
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
      if (b.getSourceType() == LessonPlanSourceType.SYLLABUS) {
        if (b.getSyllabusMappingId() == null || b.getSyllabusItemId() == null)
          throw new IllegalArgumentException("Syllabus lesson items require a mapping and syllabus item");
        SyllabusMapping mapping = syllabusMappings.findByIdAndOrganizationId(
            b.getSyllabusMappingId(), current.organizationId())
            .orElseThrow(() -> new IllegalArgumentException("Syllabus mapping not found"));
        if (!mapping.getStandardId().equals(p.getStandardId())
            || !Objects.equals(mapping.getSubjectId(), p.getSubjectId())
            || !mapping.getAcademicYearId().equals(p.getAcademicYearId()))
          throw new IllegalArgumentException("Syllabus mapping does not match the lesson plan class, subject, or academic year");
        SyllabusItem syllabusItem = syllabusItems.findAllByOrganizationIdAndSyllabusId(
            current.organizationId(), mapping.getSyllabusId()).stream()
            .filter(row -> row.getId().equals(b.getSyllabusItemId()) && "ACTIVE".equals(row.getStatus()))
            .findFirst().orElseThrow(() -> new IllegalArgumentException("Active syllabus item not found"));
        if (b.getTitle() == null || b.getTitle().isBlank()) b.setTitle(syllabusItem.getTitle());
        if (b.getDescription() == null) b.setDescription(syllabusItem.getDescription());
        if (b.getLearningObjectives() == null) b.setLearningObjectives(syllabusItem.getLearningObjectives());
        if (b.getLearningOutcomes() == null) b.setLearningOutcomes(syllabusItem.getLearningOutcomes());
      }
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

  private void syncSyllabusReferences(LessonPlan plan) {
    List<LessonPlanItem> planItems = items.findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
        current.organizationId(), plan.getId());
    List<SyllabusContentReference> pending = new ArrayList<>();
    for (LessonPlanItem item : planItems) {
      if (item.getSourceType() != LessonPlanSourceType.SYLLABUS || item.getSyllabusMappingId() == null) continue;
      SyllabusContentReference reference = new SyllabusContentReference();
      reference.setOrganizationId(current.organizationId());
      reference.setMappingId(item.getSyllabusMappingId());
      reference.setItemId(item.getSyllabusItemId());
      reference.setReferrerType("LESSON_PLAN");
      reference.setReferrerId(plan.getId());
      reference.setHistorical(false);
      reference.setCreatedBy(current.userId());
      pending.add(reference);
    }
    contentReferences.saveAll(pending);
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
      a.setVideoId(b.getVideoId());
      if (a.getFileKey() == null && b.getSyllabusBlockId() != null) {
        syllabusBlocks.findByIdAndOrganizationId(b.getSyllabusBlockId(), current.organizationId())
            .filter(block -> "ATTACHMENT".equals(block.getBlockType()) && block.getFileKey() != null)
            .ifPresent(block -> {
              a.setFileKey(block.getFileKey());
              if (a.getFileName() == null) a.setFileName(block.getFileName());
              if (a.getFileType() == null) a.setFileType(block.getFileType());
              if (a.getFileSize() == null) a.setFileSize(block.getFileSize());
            });
      }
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
    addLessonPlanLifecycleNames(m, p);
    addLessonPlanTimetable(m, p);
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
    return fullLessonPlanResponses(lessonPlans, null);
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
    addLessonPlanLifecycleNames(response, plan);
    addLessonPlanTimetable(response, plan);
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
      standardData.put("stream", standard.getStream());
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

  private void addLessonPlanLifecycleNames(Map<String, Object> response, LessonPlan plan) {
    if (plan.getPublishedBy() != null) users.findByIdAndOrganization_Id(plan.getPublishedBy(), current.organizationId())
        .ifPresent(user -> response.put("Publisher", Map.of("id", user.getId(), "first_name", user.getFirstName(), "last_name", user.getLastName())));
    if (plan.getCompletedBy() != null) users.findByIdAndOrganization_Id(plan.getCompletedBy(), current.organizationId())
        .ifPresent(user -> response.put("Completer", Map.of("id", user.getId(), "first_name", user.getFirstName(), "last_name", user.getLastName())));
  }

  private void addLessonPlanTimetable(Map<String, Object> response, LessonPlan plan) {
    if (plan.getTimetableId() == null) return;
    timetables.findById(plan.getTimetableId())
        .filter(row -> row.getOrganization().getId().equals(current.organizationId()))
        .ifPresent(row -> {
          Map<String, Object> view = new LinkedHashMap<>();
          view.put("id", row.getId());
          view.put("period_name", row.getPeriodName());
          view.put("start_time", row.getStartTime());
          view.put("end_time", row.getEndTime());
          view.put("type", row.getType());
          view.put("day_of_week", row.getDayOfWeek());
          response.put("Timetable", view);
        });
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
    response.put("items", planItems.stream().map(item -> itemView(item,
        planAttachments.stream().filter(row -> Objects.equals(row.getLessonPlanItemId(), item.getId())).toList(),
        planReferences.stream().filter(row -> Objects.equals(row.getLessonPlanItemId(), item.getId())).toList(),
        planNotes.stream().filter(row -> Objects.equals(row.getLessonPlanItemId(), item.getId())).toList())).toList());
    response.put("attachments", planAttachments.stream().filter(row -> row.getLessonPlanItemId() == null).map(this::attachmentView).toList());
    response.put("references", planReferences.stream().filter(row -> row.getLessonPlanItemId() == null).map(this::referenceView).toList());
    response.put("notes", planNotes.stream().filter(row -> row.getLessonPlanItemId() == null).map(this::noteView).toList());
  }

  private Map<String, Object> itemView(LessonPlanItem i, List<LessonPlanAttachment> itemAttachments,
      List<LessonPlanReference> itemReferences, List<LessonPlanNote> itemNotes) {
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
    m.put("attachments", itemAttachments.stream().map(this::attachmentView).toList());
    m.put("references", itemReferences.stream().map(this::referenceView).toList());
    m.put("notes", itemNotes.stream().map(this::noteView).toList());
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
    m.put("visibility", a.getVisibility());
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
