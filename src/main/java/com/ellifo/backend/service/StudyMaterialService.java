package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StudyMaterialListQueryDto;
import com.ellifo.backend.dto.StudyMaterialRequestDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class StudyMaterialService {
  private final StudyMaterialRepository materials;
  private final CurrentUserService current;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final UserRepository users;
  private final AccessibleDataService accessibleDataService;
  private final NotificationEventPublisher notificationEvents;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(StudyMaterialListQueryDto query) {
    Integer org = current.organizationId();
    Integer year = query.getAcademicYearId(), standardId = query.getStandardId(),
        subjectId = query.getSubjectId(), teacherId = query.getTeacherId(), page = query.getPage(), limit = query.getLimit();
    String search = query.getSearch();
    String role = current.role();
    boolean restricted = "STUDENT".equals(role) || "PARENT".equals(role);
    List<Integer> allowed = restricted
        ? accessibleDataService.standardIds(org, year, null) : List.of(-1);
    if (restricted && allowed.isEmpty())
      return ApiResponseDto.success(List.of()).withExtra("pagination", null);
    List<StudyMaterial> rows = materials.findFilteredByOrganization(
        org, year, restricted, allowed, standardId, subjectId, teacherId,
        search == null || search.isBlank() ? null : search.trim());
    List<StudyMaterial> all = rows;
    Map<String, Object> pagination = null;
    if (page != null && limit != null && page > 0 && limit > 0) {
      int from = Math.min((page - 1) * limit, rows.size()),
          to = Math.min(from + limit, rows.size());
      rows = rows.subList(from, to);
      pagination =
          Map.of(
              "total",
              all.size(),
              "page",
              page,
              "limit",
              limit,
              "totalPages",
              (int) Math.ceil((double) all.size() / limit));
    }
    List<Map<String, Object>> data = views(rows);
    return ApiResponseDto.success(data).withExtra("pagination", pagination);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    StudyMaterial material = requireStudyMaterial(id);
    String role = current.role();
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      Integer requestedStudent = "STUDENT".equals(role)
          ? current.accessibleStudentIds().stream().findFirst().orElse(null)
          : null;
      boolean allowed = accessibleDataService.standardIds(
          current.organizationId(), material.getAcademicYearId(), requestedStudent)
          .contains(material.getStandardId());
      if (!allowed) throw new IllegalArgumentException("Study material not found");
    }
    return ApiResponseDto.success(toStudyMaterialResponse(material));
  }

  @Transactional
  public ApiResponseDto<?> create(StudyMaterialRequestDto b) {
    StudyMaterial m = new StudyMaterial();
    m.setOrganizationId(current.organizationId());
    m.setAcademicYearId(current.academicYearId());
    m.setCreatedBy(current.userId());
    applyStudyMaterialRequest(m, b);
    m.setCreatedAt(Instant.now());
    materials.save(m);
    notificationEvents.publish(NotificationEvent.of(
        "study_material", current.organizationId(), current.userId(), m.getId(),
        "New study material: " + m.getTitle(),
        "New study material is available. Sign in to view " + m.getTitle() + ".",
        "STANDARD_STUDENTS", List.of(), List.of(m.getStandardId()), List.of(),
        m.getAcademicYearId()).withSubject(m.getSubjectId()));
    return ApiResponseDto.success("Study material created successfully", toStudyMaterialResponse(m));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, StudyMaterialRequestDto b) {
    StudyMaterial m = requireStudyMaterial(id);
    if (!"ADMIN".equals(current.role()) && !Objects.equals(m.getCreatedBy(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException(
          "You may only update your own study materials");
    applyStudyMaterialRequest(m, b);
    m.setUpdatedAt(Instant.now());
    materials.save(m);
    return ApiResponseDto.success("Study material updated successfully", toStudyMaterialResponse(m));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    StudyMaterial m = requireStudyMaterial(id);
    if (!"ADMIN".equals(current.role()) && !Objects.equals(m.getCreatedBy(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException(
          "You may only delete your own study materials");
    materials.delete(m);
    return ApiResponseDto.success("Study material deleted successfully", null);
  }

  public ApiResponseDto<?> upload(MultipartFile file) {
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("No file uploaded");
    if (file.getSize() > 25L * 1024 * 1024)
      throw new IllegalArgumentException("File larger than 25 MB");
    String original = Objects.requireNonNullElse(file.getOriginalFilename(), "upload");
    String name = UUID.randomUUID() + "-" + Path.of(original).getFileName();
    Path dir =
        Path.of("uploads", "study-materials", String.valueOf(current.organizationId()))
            .toAbsolutePath()
            .normalize();
    try {
      Files.createDirectories(dir);
      file.transferTo(dir.resolve(name));
    } catch (IOException e) {
      throw new IllegalStateException("Failed to store file", e);
    }
    String size =
        file.getSize() > 1024 * 1024
            ? String.format(Locale.ROOT, "%.1f MB", file.getSize() / 1048576.0)
            : Math.max(1, file.getSize() / 1024) + " KB";
    return ApiResponseDto.success(
        "File uploaded successfully",
        Map.of(
            "file_url",
            "/uploads/study-materials/" + current.organizationId() + "/" + name,
            "file_name",
            original,
            "file_type",
            Objects.requireNonNullElse(file.getContentType(), "application/octet-stream"),
            "file_size",
            size));
  }

  private StudyMaterial requireStudyMaterial(Integer id) {
    return materials
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Study material not found"));
  }

  private void applyStudyMaterialRequest(StudyMaterial m, StudyMaterialRequestDto b) {
    if (b.getStandardId() != null) m.setStandardId(b.getStandardId());
    if (b.getSubjectId() != null) m.setSubjectId(b.getSubjectId());
    if (b.getTitle() != null) m.setTitle(b.getTitle());
    if (b.getDescription() != null) m.setDescription(java.util.Objects.toString(b.getDescription(), null));
    if (b.getMaterialType() != null) m.setMaterialType(b.getMaterialType());
    if (b.getLinkUrl() != null) m.setLinkUrl(java.util.Objects.toString(b.getLinkUrl(), null));
    if (b.getFileUrl() != null) m.setFileUrl(java.util.Objects.toString(b.getFileUrl(), null));
    if (b.getFileName() != null) m.setFileName(java.util.Objects.toString(b.getFileName(), null));
    if (b.getFileType() != null) m.setFileType(java.util.Objects.toString(b.getFileType(), null));
    if (b.getFileSize() != null) m.setFileSize(java.util.Objects.toString(b.getFileSize(), null));
  }

  private Map<String, Object> toStudyMaterialResponse(StudyMaterial m) {
    return views(List.of(m)).get(0);
  }

  private List<Map<String, Object>> views(List<StudyMaterial> rows) {
    if (rows.isEmpty()) return List.of();
    Integer org = current.organizationId();
    List<Integer> standardIds = rows.stream().map(StudyMaterial::getStandardId).filter(Objects::nonNull).distinct().toList();
    List<Integer> subjectIds = rows.stream().map(StudyMaterial::getSubjectId).filter(Objects::nonNull).distinct().toList();
    List<Integer> creatorIds = rows.stream().map(StudyMaterial::getCreatedBy).filter(Objects::nonNull).distinct().toList();
    Map<Integer, Standard> standardById = standards.findAllByOrganization_IdAndIdIn(org, standardIds).stream()
        .collect(java.util.stream.Collectors.toMap(Standard::getId, value -> value));
    Map<Integer, Subject> subjectById = subjects.findAllByOrganization_IdAndIdIn(org, subjectIds).stream()
        .collect(java.util.stream.Collectors.toMap(Subject::getId, value -> value));
    Map<Integer, User> creatorById = users.findAllByOrganization_IdAndIdIn(org, creatorIds).stream()
        .collect(java.util.stream.Collectors.toMap(User::getId, value -> value));
    return rows.stream().map(m -> toStudyMaterialResponse(m, standardById, subjectById, creatorById)).toList();
  }

  private Map<String, Object> toStudyMaterialResponse(
      StudyMaterial m,
      Map<Integer, Standard> standardById,
      Map<Integer, Subject> subjectById,
      Map<Integer, User> creatorById) {
    Map<String, Object> x = new LinkedHashMap<>();
    x.put("id", m.getId());
    x.put("organization_id", m.getOrganizationId());
    x.put("academic_year_id", m.getAcademicYearId());
    x.put("standard_id", m.getStandardId());
    x.put("subject_id", m.getSubjectId());
    x.put("created_by", m.getCreatedBy());
    x.put("title", m.getTitle());
    x.put("description", m.getDescription());
    x.put("material_type", m.getMaterialType());
    x.put("link_url", m.getLinkUrl());
    x.put("file_url", m.getFileUrl());
    x.put("file_name", m.getFileName());
    x.put("file_type", m.getFileType());
    x.put("file_size", m.getFileSize());
    x.put("created_at", m.getCreatedAt());
    Standard standard = standardById.get(m.getStandardId());
    if (standard != null)
      x.put("Standard", Map.of("id", standard.getId(), "class_name", standard.getClassName(),
          "section", Objects.requireNonNullElse(standard.getSection(), ""), "stream", Objects.requireNonNullElse(standard.getStream(), "")));
    Subject subject = subjectById.get(m.getSubjectId());
    if (subject != null) x.put("Subject", Map.of("id", subject.getId(), "name", subject.getName()));
    User creator = creatorById.get(m.getCreatedBy());
    if (creator != null)
      x.put("Creator", Map.of("id", creator.getId(), "first_name", Objects.toString(creator.getFirstName(), ""),
          "last_name", Objects.toString(creator.getLastName(), ""), "email", Objects.toString(creator.getEmail(), ""),
          "role", Objects.toString(creator.getRole(), "")));
    return x;
  }

  private Integer parseNumber(String s) {
    try {
      return s == null ? null : Integer.valueOf(s);
    } catch (Exception e) {
      return null;
    }
  }

}
