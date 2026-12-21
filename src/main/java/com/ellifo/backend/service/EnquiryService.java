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
public class EnquiryService {
  private final EnquiryRepository enquiries;
  private final AdmissionRepository admissions;
  private final OrganizationRepository organizations;
  private final OrganizationConfigurationRepository configs;
  private final CurrentUserService current;
  private final OrganizationService orgService;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> q) {
    var rows =
        enquiries.findAllByOrganizationId(current.organizationId()).stream()
            .filter(e -> q.get("status") == null || q.get("status").equals(e.getStatus()))
            .filter(e -> q.get("source") == null || q.get("source").equals(e.getSource()))
            .filter(
                e ->
                    q.get("name") == null
                        || (e.getFirstName() + " " + e.getLastName())
                            .toLowerCase()
                            .contains(q.get("name").toLowerCase())
                        || e.getPhone()
                            .contains(q.get("phone") == null ? q.get("name") : q.get("phone")))
            .sorted(Comparator.comparing(Enquiry::getCreatedAt).reversed())
            .toList();
    int total = rows.size(),
        offset = num(q.get("offset"), 0),
        limit = Math.max(1, Math.min(200, num(q.get("limit"), 25)));
    var data = rows.stream().skip(offset).limit(limit).map(this::map).toList();
    return ApiResponseDto.success(data).withExtra("total", total);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(map(require(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(EnquiryRequestDto d) {
    Enquiry e = new Enquiry();
    e.setOrganizationId(current.organizationId());
    e.setCreatedBy(current.userId());
    apply(e, d, true);
    return ApiResponseDto.success("Enquiry created successfully", map(enquiries.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, EnquiryRequestDto d) {
    Enquiry e = require(id);
    apply(e, d, false);
    return ApiResponseDto.success("Enquiry updated successfully", map(enquiries.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Enquiry e = require(id);
    enquiries.delete(e);
    return ApiResponseDto.success("Enquiry deleted successfully", Map.of("id", id));
  }

  @Transactional
  public ApiResponseDto<?> convert(Integer id) {
    Enquiry e = require(id);
    if (e.getConvertedAdmissionId() != null)
      return ApiResponseDto.success(Map.of("admission_id", e.getConvertedAdmissionId()));
    Admission a = new Admission();
    a.setOrganizationId(current.organizationId());
    a.setAcademicYearId(orgService.currentAcademicYearId(current.organizationId()));
    a.setFirstName(e.getFirstName());
    a.setLastName(e.getLastName());
    a.setPhone(e.getPhone());
    a.setEmail(e.getEmail());
    a.setClassApplied(e.getEnquiryForClass());
    a.setNotes(e.getNotes());
    a.setFormData(e.getFormData());
    a.setSourceEnquiryId(e.getId());
    a.setCreatedBy(current.userId());
    a = admissions.save(a);
    e.setStatus("CONVERTED");
    e.setConvertedAdmissionId(a.getId());
    enquiries.save(e);
    return ApiResponseDto.success(
        "Enquiry converted to admission",
        Map.of("admission_id", a.getId(), "admission", admissionMap(a)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> formConfig() {
    return ApiResponseDto.success(config("ENQUIRY_FORM"));
  }

  @Transactional
  public ApiResponseDto<?> updateFormConfig(FormConfigurationRequestDto d) {
    saveConfig("ENQUIRY_FORM", d);
    return ApiResponseDto.success("Enquiry form configuration saved", config("ENQUIRY_FORM"));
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

  private void saveConfig(String type, FormConfigurationRequestDto d) {
    var c =
        configs
            .findByOrganization_IdAndConfigType(current.organizationId(), type)
            .orElseGet(
                () -> {
                  OrganizationConfiguration x = new OrganizationConfiguration();
                  x.setOrganization(organizations.findById(current.organizationId()).orElseThrow());
                  x.setConfigType(type);
                  x.setActive(true);
                  x.setCreatedBy(current.userId());
                  return x;
                });
    List<Map<String, Object>> fields =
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
    c.setConfigData(Map.of("fields", fields));
    c.setUpdatedBy(current.userId());
    c.setUpdatedAt(Instant.now());
    configs.save(c);
  }

  private Enquiry require(Integer id) {
    return enquiries
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found"));
  }

  private void apply(Enquiry e, EnquiryRequestDto d, boolean create) {
    if (d.firstName() != null) e.setFirstName(d.firstName());
    if (d.lastName() != null) e.setLastName(d.lastName());
    if (d.phone() != null) e.setPhone(d.phone());
    if (d.email() != null) e.setEmail(d.email());
    if (d.studentName() != null) e.setStudentName(d.studentName());
    if (d.enquiryForClass() != null) e.setEnquiryForClass(d.enquiryForClass());
    if (d.source() != null) e.setSource(d.source());
    if (d.status() != null) e.setStatus(d.status());
    if (d.notes() != null) e.setNotes(d.notes());
    if (d.formData() != null) e.setFormData(d.formData());
    if (create && (e.getFirstName() == null || e.getLastName() == null || e.getPhone() == null))
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "first_name, last_name, and phone are required");
  }

  private Map<String, Object> map(Enquiry e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("organization_id", e.getOrganizationId());
    m.put("first_name", e.getFirstName());
    m.put("last_name", e.getLastName());
    m.put("phone", e.getPhone());
    m.put("email", e.getEmail());
    m.put("student_name", e.getStudentName());
    m.put("enquiry_for_class", e.getEnquiryForClass());
    m.put("source", e.getSource());
    m.put("status", e.getStatus());
    m.put("notes", e.getNotes());
    m.put("converted_admission_id", e.getConvertedAdmissionId());
    m.put("form_data", e.getFormData());
    m.put("submitted_at", e.getSubmittedAt());
    m.put("created_at", e.getCreatedAt());
    return m;
  }

  private Map<String, Object> admissionMap(Admission a) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", a.getId());
    m.put("first_name", a.getFirstName());
    m.put("last_name", a.getLastName());
    m.put("phone", a.getPhone());
    m.put("email", a.getEmail());
    m.put("class_applied", a.getClassApplied());
    m.put("status", a.getStatus());
    m.put("source_enquiry_id", a.getSourceEnquiryId());
    return m;
  }

  private int num(String x, int d) {
    try {
      return Integer.parseInt(x);
    } catch (Exception ex) {
      return d;
    }
  }
}
