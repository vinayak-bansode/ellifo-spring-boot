package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.service.AcademicYearService;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.OrganizationService;
import java.nio.file.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/family")
@RequiredArgsConstructor
public class FamilyController {
  private static final List<String> TYPES =
      List.of("REPORT_CARD", "ID_CARD", "LC", "BF", "CERTIFICATE");
  private final CurrentUserService currentUserService;
  private final StudentRepository studentRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final GeneratedDocumentRepository documentRepository;
  private final AttendanceRepository attendanceRepository;
  private final OrganizationService organizationService;
  private final AcademicYearService academicYearService;

  @GetMapping("/children")
  public ApiResponseDto<?> children() {
    Integer org = currentUserService.organizationId(),
        year = organizationService.currentAcademicYearId(org);
    List<Map<String, Object>> out = new ArrayList<>();
    for (Student s : family()) {
      var enrollment =
          year == null
              ? Optional.<com.ellifo.backend.entity.StudentStandard>empty()
              : studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                  s.getId(), org, year);
      var standard = enrollment.map(x -> x.getStandard()).orElse(null);
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", s.getId());
      m.put("first_name", s.getFirstName());
      m.put("middle_name", s.getMiddleName());
      m.put("last_name", s.getLastName());
      m.put("email", s.getEmail());
      m.put("gender", s.getGender());
      m.put("date_of_birth", s.getDateOfBirth());
      m.put("roll_number", s.getRollNumber());
      m.put("registration_number", s.getRegistrationNumber());
      m.put("admission_number", s.getAdmissionNumber());
      m.put("photo_url", s.getPhotoUrl() == null ? s.getProfileImage() : s.getPhotoUrl());
      m.put("standard_id", standard == null ? null : standard.getId());
      m.put("class_name", standard == null ? s.getClassName() : standard.getClassName());
      m.put("section", standard == null ? s.getSection() : standard.getSection());
      m.put("stream", standard == null ? s.getStream() : standard.getStream());
      m.put("guardians", guardians(s));
      out.add(m);
    }
    return ApiResponseDto.success(out);
  }

  @GetMapping("/documents")
  public ApiResponseDto<?> documents(@RequestParam Integer student_id) {
    requireFamilyStudent(student_id);
    Integer org = currentUserService.organizationId();
    List<Map<String, Object>> out =
        documentRepository.findAllByOrganizationIdOrderByCreatedAtDesc(org).stream()
            .filter(
                d ->
                    Objects.equals(d.getReferenceId(), student_id)
                        && TYPES.contains(d.getTemplateType())
                        && "COMPLETED".equals(d.getStatus())
                        && !Boolean.TRUE.equals(d.getLocked())
                        && d.getPublicUrl() != null)
            .map(
                d -> {
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("id", d.getId());
                  m.put("type", d.getTemplateType());
                  m.put("label", label(d.getTemplateType()));
                  m.put("filename", d.getFilename());
                  m.put("file_size", d.getFileSize());
                  m.put("academic_year_id", d.getAcademicYearId());
                  m.put("created_at", d.getCreatedAt());
                  return m;
                })
            .toList();
    return ApiResponseDto.success(out);
  }

  @GetMapping("/documents/{id}/download")
  public ResponseEntity<Resource> download(@PathVariable Integer id) {
    Integer org = currentUserService.organizationId();
    var family = family();
    Set<Integer> ids = new HashSet<>();
    family.forEach(s -> ids.add(s.getId()));
    var d =
        documentRepository
            .findByIdAndOrganizationId(id, org)
            .filter(
                x ->
                    TYPES.contains(x.getTemplateType())
                        && ids.contains(x.getReferenceId())
                        && x.getPublicUrl() != null)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
    if (!Boolean.FALSE.equals(d.getLocked()))
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN,
          "This document is currently locked by the school and is not yet available for viewing.");
    String path = d.getFilePath() == null ? d.getPublicUrl() : d.getFilePath();
    String filename =
        d.getFilename() == null
            ? d.getTemplateType().toLowerCase() + "-" + id + ".pdf"
            : d.getFilename();
    Path root = Path.of("uploads").toAbsolutePath().normalize();
    Path file = root.resolve(path.replaceFirst("^/uploads/?", "")).normalize();
    if (!file.startsWith(root) || !Files.isRegularFile(file))
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "This document file is no longer available. Please ask the school to generate it again.");
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(filename).build().toString())
        .header("fileName", filename)
        .body(new FileSystemResource(file));
  }

  @GetMapping("/attendance")
  public ApiResponseDto<?> attendance(
      @RequestParam Integer student_id, @RequestParam(required = false) Integer academic_year_id) {
    requireFamilyStudent(student_id);
    Integer org = currentUserService.organizationId(),
        year =
            academic_year_id == null
                ? organizationService.currentAcademicYearId(org)
                : academic_year_id;
    if (year == null || academicYearService.findInOrganization(year, org).isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found");
    var rows =
        attendanceRepository
            .findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
                org, student_id, year);
    long present = rows.stream().filter(com.ellifo.backend.entity.Attendance::isPresent).count();
    List<Map<String, Object>> records =
        rows.stream()
            .map(
                a -> {
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("id", a.getId());
                  m.put("student_id", student_id);
                  m.put("standard_id", a.getStandard().getId());
                  m.put("academic_year_id", year);
                  m.put("attendance_date", a.getAttendanceDate());
                  m.put("is_present", a.isPresent());
                  m.put("reason", a.getReason());
                  m.put("marked_by_name", a.getMarkedBy());
                  m.put("created_at", a.getCreatedAt());
                  return m;
                })
            .toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("student_id", student_id);
    data.put("total_days", rows.size());
    data.put("present_days", present);
    data.put("absent_days", rows.size() - present);
    data.put("attendance_percentage", rows.isEmpty() ? 0.0 : present * 100.0 / rows.size());
    data.put("records", records);
    return ApiResponseDto.success(data);
  }

  private List<Student> family() {
    Integer org = currentUserService.organizationId();
    String role = currentUserService.role();
    var user = currentUserService.requireUser(currentUserService.userId());
    if ("STUDENT".equals(role))
      return studentRepository
          .findFirstByOrganization_IdAndEmailIgnoreCase(org, user.getEmail())
          .map(List::of)
          .orElse(List.of());
    if ("PARENT".equals(role))
      return studentRepository.findAllByOrganization_Id(org).stream()
          .filter(
              s ->
                  same(s.getParentEmail(), user.getEmail())
                      || same(s.getFatherEmail(), user.getEmail())
                      || same(s.getMotherEmail(), user.getEmail())
                      || samePhone(s.getParentPhone(), user.getPhone())
                      || samePhone(s.getFatherPhone(), user.getPhone())
                      || samePhone(s.getMotherPhone(), user.getPhone()))
          .filter(s -> s.getActive() == null || s.getActive())
          .toList();
    throw new ResponseStatusException(
        HttpStatus.FORBIDDEN, "Only students and parents can use family services");
  }

  private void requireFamilyStudent(Integer id) {
    if (family().stream().noneMatch(s -> s.getId().equals(id)))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
  }

  private List<Map<String, Object>> guardians(Student s) {
    List<Map<String, Object>> a = new ArrayList<>();
    addGuardian(
        a,
        "Father",
        s.getFatherName(),
        s.getFatherPhone(),
        s.getFatherEmail(),
        s.getFatherOccupation());
    addGuardian(
        a,
        "Mother",
        s.getMotherName(),
        s.getMotherPhone(),
        s.getMotherEmail(),
        s.getMotherOccupation());
    addGuardian(
        a,
        "Guardian",
        s.getParentName(),
        s.getParentPhone(),
        s.getParentEmail(),
        s.getParentOccupation());
    return a;
  }

  private void addGuardian(
      List<Map<String, Object>> out,
      String relation,
      String name,
      String phone,
      String email,
      String occupation) {
    if (name == null && phone == null && email == null) return;
    Map<String, Object> g = new LinkedHashMap<>();
    g.put("relation", relation);
    g.put("name", name);
    g.put("phone", phone);
    g.put("email", email);
    g.put("occupation", occupation);
    out.add(g);
  }

  private String label(String type) {
    return switch (type) {
      case "REPORT_CARD" -> "Report Card";
      case "ID_CARD" -> "ID Card";
      case "LC" -> "Leaving Certificate";
      case "BF" -> "Bonafide Certificate";
      default -> "Certificate";
    };
  }

  private boolean same(String a, String b) {
    return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
  }

  private boolean samePhone(String a, String b) {
    if (a == null || b == null) return false;
    String x = a.replaceAll("\\D", ""), y = b.replaceAll("\\D", "");
    return x.length() >= 10
        && y.length() >= 10
        && x.substring(x.length() - 10).equals(y.substring(y.length() - 10));
  }
}
