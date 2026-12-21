package com.ellifo.backend.service;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdmissionService {
  private final AdmissionRepository admissions;
  private final StudentRepository students;
  private final OrganizationRepository organizations;
  private final OrganizationConfigurationRepository configs;
  private final CurrentUserService current;
  private final OrganizationService orgService;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> q) {
    var rows =
        admissions.findAllByOrganizationId(current.organizationId()).stream()
            .filter(a -> q.get("status") == null || q.get("status").equals(a.getStatus()))
            .filter(
                a ->
                    q.get("class_applied") == null
                        || q.get("class_applied").equalsIgnoreCase(a.getClassApplied()))
            .filter(
                a ->
                    q.get("academic_year_id") == null
                        || q.get("academic_year_id").equals(String.valueOf(a.getAcademicYearId())))
            .filter(
                a ->
                    q.get("name") == null
                        || (a.getFirstName() + " " + a.getLastName())
                            .toLowerCase()
                            .contains(q.get("name").toLowerCase())
                        || a.getPhone()
                            .contains(q.get("phone") == null ? q.get("name") : q.get("phone")))
            .sorted(Comparator.comparing(Admission::getCreatedAt).reversed())
            .toList();
    int total = rows.size(),
        offset = num(q.get("offset"), 0),
        limit = Math.max(1, Math.min(200, num(q.get("limit"), 25)));
    return ApiResponseDto.success(rows.stream().skip(offset).limit(limit).map(this::map).toList())
        .withExtra("total", total);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(map(require(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(AdmissionRequestDto d) {
    Admission a = new Admission();
    a.setOrganizationId(current.organizationId());
    a.setAcademicYearId(orgService.currentAcademicYearId(current.organizationId()));
    a.setCreatedBy(current.userId());
    apply(a, d, true);
    return ApiResponseDto.success("Admission created successfully", map(admissions.save(a)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, AdmissionRequestDto d) {
    Admission a = require(id);
    apply(a, d, false);
    return ApiResponseDto.success("Admission updated successfully", map(admissions.save(a)));
  }

  @Transactional
  public ApiResponseDto<?> status(Integer id, AdmissionStatusRequestDto d) {
    Admission a = require(id);
    if (!List.of("PENDING", "UNDER_REVIEW", "APPROVED", "REJECTED", "CONVERTED")
        .contains(d.status()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid admission status");
    a.setStatus(d.status());
    a.setReviewedBy(current.userId());
    a.setReviewedAt(Instant.now());
    return ApiResponseDto.success("Admission status updated", map(admissions.save(a)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    admissions.delete(require(id));
    return ApiResponseDto.success("Admission deleted successfully", Map.of("id", id));
  }

  @Transactional
  public ApiResponseDto<?> convert(Integer id) {
    Admission a = require(id);
    if (a.getConvertedStudentId() != null)
      return ApiResponseDto.success(Map.of("student_id", a.getConvertedStudentId()));
    if (!"APPROVED".equals(a.getStatus()))
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Approve the admission before converting it");
    Student s = new Student();
    s.setOrganization(organizations.findById(current.organizationId()).orElseThrow());
    s.setFirstName(a.getFirstName());
    s.setLastName(a.getLastName());
    s.setPhone(a.getPhone());
    s.setEmail(a.getEmail());
    s.setGender(a.getGender());
    s.setDateOfBirth(a.getDateOfBirth());
    s.setClassName(a.getClassApplied());
    s.setAdmissionDate(java.time.LocalDate.now());
    s.setActive(true);
    s = students.save(s);
    a.setConvertedStudentId(s.getId());
    a.setStatus("CONVERTED");
    a.setReviewedBy(current.userId());
    a.setReviewedAt(Instant.now());
    admissions.save(a);
    return ApiResponseDto.success(
        "Admission converted to student",
        Map.of(
            "student_id",
            s.getId(),
            "student",
            Map.of("id", s.getId(), "first_name", s.getFirstName(), "last_name", s.getLastName())));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> formConfig() {
    return ApiResponseDto.success(config("ADMISSION_FORM"));
  }

  @Transactional
  public ApiResponseDto<?> updateFormConfig(FormConfigurationRequestDto d) {
    var c =
        configs
            .findByOrganization_IdAndConfigType(current.organizationId(), "ADMISSION_FORM")
            .orElseGet(
                () -> {
                  OrganizationConfiguration x = new OrganizationConfiguration();
                  x.setOrganization(organizations.findById(current.organizationId()).orElseThrow());
                  x.setConfigType("ADMISSION_FORM");
                  x.setActive(true);
                  x.setCreatedBy(current.userId());
                  return x;
                });
    List<Map<String, Object>> fs =
        d.fields().stream()
            .map(
                f -> {
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("name", f.name());
                  m.put("label", f.label());
                  m.put("type", f.type());
                  m.put("required", Boolean.TRUE.equals(f.required()));
                  m.put("enabled", !Boolean.FALSE.equals(f.enabled()));
                  m.put("order", f.order() == null ? 0 : f.order());
                  if (f.options() != null) m.put("options", f.options());
                  return m;
                })
            .toList();
    c.setConfigData(Map.of("fields", fs));
    c.setUpdatedBy(current.userId());
    c.setUpdatedAt(Instant.now());
    configs.save(c);
    return formConfig();
  }

  private List<Map<String, Object>> config(String type) {
    return configs
        .findByOrganization_IdAndConfigType(current.organizationId(), type)
        .map(
            c -> {
              Object f = c.getConfigData().get("fields");
              return f instanceof List<?> l
                  ? (List<Map<String, Object>>) l
                  : List.<Map<String, Object>>of();
            })
        .orElse(
            List.of(
                Map.of(
                    "name",
                    "first_name",
                    "label",
                    "First name",
                    "type",
                    "text",
                    "required",
                    true,
                    "enabled",
                    true,
                    "order",
                    0),
                Map.of(
                    "name",
                    "last_name",
                    "label",
                    "Last name",
                    "type",
                    "text",
                    "required",
                    true,
                    "enabled",
                    true,
                    "order",
                    1),
                Map.of(
                    "name",
                    "phone",
                    "label",
                    "Phone",
                    "type",
                    "tel",
                    "required",
                    true,
                    "enabled",
                    true,
                    "order",
                    2)));
  }

  private Admission require(Integer id) {
    return admissions
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Admission not found"));
  }

  private void apply(Admission a, AdmissionRequestDto d, boolean create) {
    if (d.firstName() != null) a.setFirstName(d.firstName());
    if (d.lastName() != null) a.setLastName(d.lastName());
    if (d.phone() != null) a.setPhone(d.phone());
    if (d.email() != null) a.setEmail(d.email());
    if (d.dateOfBirth() != null) a.setDateOfBirth(d.dateOfBirth());
    if (d.gender() != null) a.setGender(d.gender());
    if (d.classApplied() != null) a.setClassApplied(d.classApplied());
    if (d.status() != null) a.setStatus(d.status());
    if (d.standardId() != null) a.setStandardId(d.standardId());
    if (d.sourceEnquiryId() != null) a.setSourceEnquiryId(d.sourceEnquiryId());
    if (d.notes() != null) a.setNotes(d.notes());
    if (d.formData() != null) a.setFormData(d.formData());
    if (create && (a.getFirstName() == null || a.getLastName() == null || a.getPhone() == null))
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "first_name, last_name, and phone are required");
  }

  private Map<String, Object> map(Admission a) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", a.getId());
    m.put("organization_id", a.getOrganizationId());
    m.put("academic_year_id", a.getAcademicYearId());
    m.put("first_name", a.getFirstName());
    m.put("last_name", a.getLastName());
    m.put("phone", a.getPhone());
    m.put("email", a.getEmail());
    m.put("date_of_birth", a.getDateOfBirth());
    m.put("gender", a.getGender());
    m.put("class_applied", a.getClassApplied());
    m.put("status", a.getStatus());
    m.put("standard_id", a.getStandardId());
    m.put("source_enquiry_id", a.getSourceEnquiryId());
    m.put("converted_student_id", a.getConvertedStudentId());
    m.put("reviewed_by", a.getReviewedBy());
    m.put("reviewed_at", a.getReviewedAt());
    m.put("notes", a.getNotes());
    m.put("form_data", a.getFormData());
    m.put("submitted_at", a.getSubmittedAt());
    m.put("created_at", a.getCreatedAt());
    return m;
  }

  private int num(String x, int d) {
    try {
      return Integer.parseInt(x);
    } catch (Exception e) {
      return d;
    }
  }
}
