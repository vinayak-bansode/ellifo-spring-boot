package com.ellifo.backend.service;

import com.ellifo.backend.constants.EnquirySource;
import com.ellifo.backend.constants.EnquiryStatus;
import com.ellifo.backend.dto.*;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EnquiryService {
  private final EnquiryRepository enquiries;
  private final AdmissionRepository admissions;
  private final OrganizationConfigurationRepository configs;
  private final CurrentUserService current;
  private final EntityManager entityManager;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(EnquiryListQueryDto query) {
    int offset = Math.max(0, query.getOffset() == null ? 0 : query.getOffset());
    int limit = Math.max(1, Math.min(200, query.getLimit() == null ? 25 : query.getLimit()));
    var page = enquiries.findFilteredByOrganization(
        current.organizationId(),
        query.getStatus() == null || query.getStatus().isBlank()
            ? null : EnquiryStatus.valueOf(query.getStatus().toUpperCase(Locale.ROOT)),
        query.getSource() == null || query.getSource().isBlank()
            ? null : EnquirySource.valueOf(query.getSource().toUpperCase(Locale.ROOT)), query.getName(),
        query.getPhone(), PageRequest.of(offset / limit, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
    return ApiResponseDto.success(page.getContent().stream().map(this::toEnquiryResponse).toList())
        .withExtra("total", page.getTotalElements());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(toEnquiryResponse(requireEnquiry(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(EnquiryRequestDto d) {
    Enquiry e = new Enquiry();
    e.setOrganizationId(current.organizationId());
    e.setCreatedBy(current.userId());
    applyEnquiryRequest(e, d);
    return ApiResponseDto.success("Enquiry created successfully", toEnquiryResponse(enquiries.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, EnquiryRequestDto d) {
    Enquiry e = requireEnquiry(id);
    applyEnquiryRequest(e, d);
    return ApiResponseDto.success("Enquiry updated successfully", toEnquiryResponse(enquiries.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Enquiry e = requireEnquiry(id);
    enquiries.delete(e);
    return ApiResponseDto.success("Enquiry deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<?> convertToAdmission(Integer id) {
    Enquiry e = requireEnquiry(id);
    if (e.getConvertedAdmissionId() != null)
      return ApiResponseDto.success(new com.ellifo.backend.dto.AdmissionIdResponseDto(e.getConvertedAdmissionId()));
    Admission a = new Admission();
    a.setOrganizationId(current.organizationId());
    a.setAcademicYearId(current.academicYearId());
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
    e.setStatus(EnquiryStatus.CONVERTED);
    e.setConvertedAdmissionId(a.getId());
    enquiries.save(e);
    return ApiResponseDto.success(
        "Enquiry converted to admission",
        Map.of("admission_id", a.getId(), "admission", admissionMap(a)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> formConfig() {
    return ApiResponseDto.success(formFields("enquiry_form_config", "ENQUIRY_FORM"));
  }

  @Transactional
  public ApiResponseDto<?> updateFormConfig(FormConfigurationRequestDto d) {
    saveConfig("enquiry_form_config", d, Set.of("first_name", "last_name", "phone"));
    return ApiResponseDto.success("Enquiry form configuration saved", formFields("enquiry_form_config", "ENQUIRY_FORM"));
  }

  private List<Map<String, Object>> formFields(String type, String legacyType) {
    return configs.findByOrganization_IdAndConfigType(current.organizationId(), type)
        .or(() -> configs.findByOrganization_IdAndConfigType(current.organizationId(), legacyType))
        .filter(OrganizationConfiguration::isActive)
        .map(configuration -> configuration.getConfigData().get("fields"))
        .filter(List.class::isInstance)
        .map(fields -> (List<Map<String, Object>>) fields)
        .orElseGet(com.ellifo.backend.constants.PublicFormFieldDefaults::enquiryFields);
  }

  private void saveConfig(String type, FormConfigurationRequestDto d, Set<String> coreFields) {
    if (d.fields().stream().anyMatch(f -> coreFields.contains(f.name()) && Boolean.FALSE.equals(f.enabled())))
      throw new IllegalArgumentException("Required form fields cannot be disabled");
    var c =
        configs
            .findByOrganization_IdAndConfigType(current.organizationId(), type)
            .orElseGet(
                () -> {
                  OrganizationConfiguration x = new OrganizationConfiguration();
                  x.setOrganization(entityManager.getReference(Organization.class, current.organizationId()));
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

  private Enquiry requireEnquiry(Integer id) {
    return enquiries
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found"));
  }

  private void applyEnquiryRequest(Enquiry e, EnquiryRequestDto d) {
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
  }

  private Map<String, Object> toEnquiryResponse(Enquiry e) {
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

  private int parseNumber(String x, int d) {
    try {
      return Integer.parseInt(x);
    } catch (Exception ex) {
      return d;
    }
  }
}
