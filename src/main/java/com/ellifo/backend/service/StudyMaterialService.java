package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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
  private final StudentStandardRepository studentStandards;
  private final UserRepository users;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> q) {
    User user = current.requireUser(current.userId());
    Integer org = current.organizationId();
    int year =
        q.get("academic_year_id") == null
            ? user.getOrganization().getCurrentAcademicYear().getId()
            : Integer.parseInt(q.get("academic_year_id"));
    List<StudyMaterial> rows =
        materials.findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(org, year);
    String role = current.role();
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      Set<Integer> allowed = new HashSet<>();
      if ("STUDENT".equals(role)) { // user email identifies the student record
        currentStudentId(user, org)
            .ifPresent(
                sid ->
                    studentStandards
                        .findAllByStudent_IdAndOrganization_IdOrderByIdDesc(sid, org)
                        .stream()
                        .filter(ss -> ss.getAcademicYear().getId().equals(year))
                        .forEach(ss -> allowed.add(ss.getStandard().getId())));
      } else {
        studentsForParent(user, org)
            .forEach(
                st ->
                    studentStandards
                        .findAllByStudent_IdAndOrganization_IdOrderByIdDesc(st.getId(), org)
                        .stream()
                        .filter(ss -> ss.getAcademicYear().getId().equals(year))
                        .forEach(ss -> allowed.add(ss.getStandard().getId())));
      }
      rows = rows.stream().filter(m -> allowed.contains(m.getStandardId())).toList();
    }
    if (q.get("standard_id") != null) {
      int id = Integer.parseInt(q.get("standard_id"));
      rows = rows.stream().filter(m -> m.getStandardId() == id).toList();
    }
    if (q.get("subject_id") != null) {
      int id = Integer.parseInt(q.get("subject_id"));
      rows = rows.stream().filter(m -> m.getSubjectId() == id).toList();
    }
    if (q.get("teacher_id") != null) {
      int id = Integer.parseInt(q.get("teacher_id"));
      rows = rows.stream().filter(m -> Objects.equals(m.getCreatedBy(), id)).toList();
    }
    if (q.get("search") != null && !q.get("search").isBlank()) {
      String s = q.get("search").toLowerCase();
      rows =
          rows.stream()
              .filter(
                  m ->
                      (m.getTitle()
                              + " "
                              + m.getDescription()
                              + " "
                              + m.getFileName()
                              + " "
                              + m.getLinkUrl())
                          .toLowerCase()
                          .contains(s))
              .toList();
    }
    Integer page = num(q.get("page")), limit = num(q.get("limit"));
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
    List<Map<String, Object>> data = rows.stream().map(this::view).toList();
    return ApiResponseDto.success(data).withExtra("pagination", pagination);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    StudyMaterial material = find(id);
    String role = current.role();
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      User actor = current.requireUser(current.userId());
      List<Student> family =
          "STUDENT".equals(role)
              ? students
                  .findFirstByOrganization_IdAndEmailIgnoreCase(
                      current.organizationId(), actor.getEmail())
                  .map(List::of)
                  .orElse(List.of())
              : students.findAllByOrganization_IdAndParentEmailIgnoreCase(
                  current.organizationId(), actor.getEmail());
      boolean allowed =
          family.stream()
              .anyMatch(
                  student ->
                      studentStandards
                          .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                              student.getId(),
                              current.organizationId(),
                              material.getAcademicYearId())
                          .map(
                              enrollment ->
                                  Objects.equals(
                                      enrollment.getStandard().getId(), material.getStandardId()))
                          .orElse(false));
      if (!allowed) throw new IllegalArgumentException("Study material not found");
    }
    return ApiResponseDto.success(view(material));
  }

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> b) {
    User u = current.requireUser(current.userId());
    StudyMaterial m = new StudyMaterial();
    m.setOrganizationId(current.organizationId());
    m.setAcademicYearId(u.getOrganization().getCurrentAcademicYear().getId());
    m.setCreatedBy(u.getId());
    apply(m, b);
    m.setCreatedAt(Instant.now());
    materials.save(m);
    return ApiResponseDto.success("Study material created successfully", view(m));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> b) {
    StudyMaterial m = find(id);
    if (!"ADMIN".equals(current.role()) && !Objects.equals(m.getCreatedBy(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException(
          "You may only update your own study materials");
    apply(m, b);
    m.setUpdatedAt(Instant.now());
    materials.save(m);
    return ApiResponseDto.success("Study material updated successfully", view(m));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    StudyMaterial m = find(id);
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

  private StudyMaterial find(Integer id) {
    return materials
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Study material not found"));
  }

  private void apply(StudyMaterial m, Map<String, Object> b) {
    if (b.get("standard_id") != null) {
      int id = Integer.parseInt(String.valueOf(b.get("standard_id")));
      standards
          .findByIdAndOrganization_Id(id, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Standard not found"));
      m.setStandardId(id);
    }
    if (b.get("subject_id") != null) {
      int id = Integer.parseInt(String.valueOf(b.get("subject_id")));
      subjects
          .findByIdAndOrganization_Id(id, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Subject not found"));
      m.setSubjectId(id);
    }
    if (b.get("title") != null) m.setTitle(String.valueOf(b.get("title")).trim());
    if (m.getTitle() == null || m.getTitle().isBlank())
      throw new IllegalArgumentException("Title is required");
    if (b.containsKey("description")) m.setDescription(str(b.get("description")));
    if (b.get("material_type") != null) m.setMaterialType(String.valueOf(b.get("material_type")));
    if (b.containsKey("link_url")) m.setLinkUrl(str(b.get("link_url")));
    if (b.containsKey("file_url")) m.setFileUrl(str(b.get("file_url")));
    if (b.containsKey("file_name")) m.setFileName(str(b.get("file_name")));
    if (b.containsKey("file_type")) m.setFileType(str(b.get("file_type")));
    if (b.containsKey("file_size")) m.setFileSize(str(b.get("file_size")));
  }

  private Map<String, Object> view(StudyMaterial m) {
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
    standards
        .findByIdAndOrganization_Id(m.getStandardId(), m.getOrganizationId())
        .ifPresent(
            s ->
                x.put(
                    "Standard",
                    Map.of(
                        "id",
                        s.getId(),
                        "class_name",
                        s.getClassName(),
                        "section",
                        Objects.requireNonNullElse(s.getSection(), ""))));
    subjects
        .findByIdAndOrganization_Id(m.getSubjectId(), m.getOrganizationId())
        .ifPresent(s -> x.put("Subject", Map.of("id", s.getId(), "name", s.getName())));
    users
        .findByIdAndOrganization_Id(m.getCreatedBy(), m.getOrganizationId())
        .ifPresent(
            u ->
                x.put(
                    "Creator",
                    Map.of(
                        "id",
                        u.getId(),
                        "first_name",
                        Objects.toString(u.getFirstName(), ""),
                        "last_name",
                        Objects.toString(u.getLastName(), ""),
                        "email",
                        Objects.toString(u.getEmail(), ""),
                        "role",
                        Objects.toString(u.getRole(), ""))));
    return x;
  }

  private Optional<Integer> currentStudentId(User u, int org) {
    return students
        .findFirstByOrganization_IdAndEmailIgnoreCase(org, u.getEmail())
        .map(Student::getId);
  }

  private List<Student> studentsForParent(User u, int org) {
    return students.findAllByOrganization_IdAndParentEmailIgnoreCase(org, u.getEmail());
  }

  private final StudentRepository students;

  private Integer num(String s) {
    try {
      return s == null ? null : Integer.valueOf(s);
    } catch (Exception e) {
      return null;
    }
  }

  private String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }
}
