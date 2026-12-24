package com.ellifo.backend.service;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.constants.AdmissionStatus;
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
public class AdmissionService {
  private final AdmissionRepository admissions;
  private final StudentRepository students;
  private final OrganizationConfigurationRepository configs;
  private final CurrentUserService current;
  private final EntityManager entityManager;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(AdmissionListQueryDto query) {
    int offset = Math.max(0, query.getOffset() == null ? 0 : query.getOffset());
    int limit = Math.max(1, Math.min(200, query.getLimit() == null ? 25 : query.getLimit()));
    String name = query.getName();
    String phone = query.getPhone();
    String search = name != null && !name.isBlank() && name.equalsIgnoreCase(phone)
        ? name.trim()
        : null;
    var page = admissions.findFilteredByOrganization(
        current.organizationId(),
        query.getStatus() == null || query.getStatus().isBlank()
            ? null
            : AdmissionStatus.valueOf(query.getStatus().toUpperCase(Locale.ROOT)),
        query.getClassApplied(), query.getAcademicYearId(),
        search == null ? name : null, search == null ? phone : null, search,
        PageRequest.of(offset / limit, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
    return ApiResponseDto.success(page.getContent().stream().map(this::toAdmissionResponse).toList())
        .withExtra("total", page.getTotalElements());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(toAdmissionResponse(requireAdmission(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(AdmissionRequestDto d) {
    Admission a = new Admission();
    a.setOrganizationId(current.organizationId());
    a.setAcademicYearId(current.academicYearId());
    a.setCreatedBy(current.userId());
    applyAdmissionRequest(a, d);
    return ApiResponseDto.success("Admission created successfully", toAdmissionResponse(admissions.save(a)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, AdmissionRequestDto d) {
    Admission a = requireAdmission(id);
    applyAdmissionRequest(a, d);
    return ApiResponseDto.success("Admission updated successfully", toAdmissionResponse(admissions.save(a)));
  }

  @Transactional
  public ApiResponseDto<?> status(Integer id, AdmissionStatusRequestDto d) {
    Admission a = requireAdmission(id);
    a.setStatus(d.status());
    a.setReviewedBy(current.userId());
    a.setReviewedAt(Instant.now());
    return ApiResponseDto.success("Admission status updated", toAdmissionResponse(admissions.save(a)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    admissions.delete(requireAdmission(id));
    return ApiResponseDto.success("Admission deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<?> convertToStudent(Integer id) {
    Admission a = requireAdmission(id);
    if (a.getConvertedStudentId() != null)
      return ApiResponseDto.success(new com.ellifo.backend.dto.StudentIdResponseDto(a.getConvertedStudentId()));
    if (a.getStatus() != AdmissionStatus.APPROVED)
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Approve the admission before converting it");
    Student s = new Student();
    s.setOrganization(entityManager.getReference(Organization.class, current.organizationId()));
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
    a.setStatus(AdmissionStatus.CONVERTED);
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
    return ApiResponseDto.success(formFields("admission_form_config", "ADMISSION_FORM"));
  }

  @Transactional
  public ApiResponseDto<?> updateFormConfig(FormConfigurationRequestDto d) {
    var c = configs
        .findByOrganization_IdAndConfigType(current.organizationId(), "admission_form_config")
        .or(() -> configs.findByOrganization_IdAndConfigType(current.organizationId(), "ADMISSION_FORM"))
        .orElseGet(
            () -> {
              OrganizationConfiguration x = new OrganizationConfiguration();
              x.setOrganization(entityManager.getReference(Organization.class, current.organizationId()));
              x.setConfigType("admission_form_config");
              x.setActive(true);
              x.setCreatedBy(current.userId());
              return x;
            });
    if (d.fields().stream().anyMatch(f -> Set.of("first_name", "last_name", "phone").contains(f.name())
        && Boolean.FALSE.equals(f.enabled())))
      throw new IllegalArgumentException("Required form fields cannot be disabled");
    List<Map<String, Object>> fs = d.fields().stream()
        .map(
            f -> {
              Map<String, Object> m = new LinkedHashMap<>();
              m.put("name", f.name());
              m.put("label", f.label());
              m.put("type", f.type());
              m.put("required", Boolean.TRUE.equals(f.required()));
              m.put("enabled", !Boolean.FALSE.equals(f.enabled()));
              m.put("order", f.order() == null ? 0 : f.order());
              if (f.options() != null)
                m.put("options", f.options());
              return m;
            })
        .toList();
    c.setConfigData(Map.of("fields", fs));
    c.setUpdatedBy(current.userId());
    c.setUpdatedAt(Instant.now());
    configs.save(c);
    return formConfig();
  }

  private List<Map<String, Object>> formFields(String type, String legacyType) {
    return configs.findByOrganization_IdAndConfigType(current.organizationId(), type)
        .or(() -> configs.findByOrganization_IdAndConfigType(current.organizationId(), legacyType))
        .filter(OrganizationConfiguration::isActive)
        .map(configuration -> configuration.getConfigData().get("fields"))
        .filter(List.class::isInstance)
        .map(fields -> (List<Map<String, Object>>) fields)
        .orElseGet(com.ellifo.backend.constants.PublicFormFieldDefaults::admissionFields);
  }

  private Admission requireAdmission(Integer id) {
    return admissions
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Admission not found"));
  }

  private void applyAdmissionRequest(Admission a, AdmissionRequestDto d) {
    if (d.firstName() != null)
      a.setFirstName(d.firstName());
    if (d.lastName() != null)
      a.setLastName(d.lastName());
    if (d.phone() != null)
      a.setPhone(d.phone());
    if (d.email() != null)
      a.setEmail(d.email());
    if (d.dateOfBirth() != null)
      a.setDateOfBirth(d.dateOfBirth());
    if (d.gender() != null)
      a.setGender(d.gender());
    if (d.classApplied() != null)
      a.setClassApplied(d.classApplied());
    if (d.status() != null)
      a.setStatus(d.status());
    if (d.standardId() != null)
      a.setStandardId(d.standardId());
    if (d.sourceEnquiryId() != null)
      a.setSourceEnquiryId(d.sourceEnquiryId());
    if (d.notes() != null)
      a.setNotes(d.notes());
    if (d.formData() != null)
      a.setFormData(d.formData());
  }

  private Map<String, Object> toAdmissionResponse(Admission a) {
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

}
