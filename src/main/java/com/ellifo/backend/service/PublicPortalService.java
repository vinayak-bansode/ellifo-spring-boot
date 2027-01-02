package com.ellifo.backend.service;

import com.ellifo.backend.constants.AdmissionStatus;
import com.ellifo.backend.constants.ContactEnquiryStatus;
import com.ellifo.backend.constants.EnquirySource;
import com.ellifo.backend.constants.EnquiryStatus;
import com.ellifo.backend.constants.PublicFormFieldDefaults;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.ContactEnquiryRequestDto;
import com.ellifo.backend.dto.PublicFormSubmissionDto;
import com.ellifo.backend.entity.ContactEnquiry;
import com.ellifo.backend.entity.Enquiry;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.AdmissionRepository;
import com.ellifo.backend.repository.ContactEnquiryRepository;
import com.ellifo.backend.repository.EnquiryRepository;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PublicPortalService {
  private final OrganizationRepository organizations;
  private final OrganizationAssetStorageService organizationAssets;
  private final OrganizationConfigurationRepository configurations;
  private final EnquiryRepository enquiries;
  private final AdmissionRepository admissions;
  private final ContactEnquiryRepository contactEnquiries;
  private final com.ellifo.backend.repository.StandardRepository standards;
  private final com.ellifo.backend.repository.AcademicYearRepository academicYears;

  @Transactional
  public ApiResponseDto<?> submitContact(ContactEnquiryRequestDto request) {
    ContactEnquiry enquiry = new ContactEnquiry();
    enquiry.setName(request.name());
    enquiry.setEmail(request.email());
    enquiry.setPhone(request.phone());
    enquiry.setSubject(request.subject());
    enquiry.setMessage(request.message());
    enquiry.setOrganizationName(request.organizationName());
    enquiry.setCity(request.city());
    enquiry.setAddress(request.address());
    enquiry.setMapsUrl(request.mapsUrl());
    enquiry.setSource(Objects.requireNonNullElse(request.source(), "website"));
    enquiry.setStatus(ContactEnquiryStatus.NEW);
    Map<String, Object> extra = request.extraData();
    if (extra != null) {
      Map<String, Object> normalized = new LinkedHashMap<>();
      normalized.putAll(extra);
      enquiry.setExtraData(normalized);
    }
    contactEnquiries.save(enquiry);
    return ApiResponseDto.success(
        "Contact enquiry submitted successfully", Map.of("id", enquiry.getId()));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> resolveTenant(String slug) {
    Organization organization =
        organizations
            .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(slug)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "School not found"));
    return ApiResponseDto.success("School resolved successfully", null)
        .withExtra("school", school(organization));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> form(String token, String type) {
    Organization organization = organization(token);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("organization", school(organization));
    List<Map<String, Object>> fields = PublicFormFieldDefaults.enabledFields(formFields(organization.getId(), type));
    if ("ADMISSION_FORM".equals(type)) {
      var currentYear = academicYears.findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(organization.getId());
      var classes = currentYear
          .map(year -> standards.findAllByOrganization_IdAndAcademicYear_Id(organization.getId(), year.getId()))
          .orElseGet(() -> standards.findAllByOrganization_Id(organization.getId()));
      var options = classes.stream().map(com.ellifo.backend.entity.Standard::getDisplayLabel)
          .filter(label -> !label.isBlank()).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
      fields = fields.stream().map(field -> {
        if (!"class_applied".equals(field.get("name"))) return field;
        Map<String, Object> dropdown = new LinkedHashMap<>(field);
        dropdown.put("type", "select");
        dropdown.put("options", options);
        return dropdown;
      }).toList();
    }
    data.put("fields", fields);
    return ApiResponseDto.success("Form retrieved successfully", data);
  }

  /** Serves only the logo of the active school identified by its public form token. */
  @Transactional(readOnly = true)
  public org.springframework.core.io.Resource publicLogo(String token) {
    Organization school = organization(token);
    String logo = school.getLogoUrl();
    if (logo == null || !(logo.startsWith("/api/organizations/assets/logo/")
        || logo.startsWith("/organizations/assets/logo/"))) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "School logo not found");
    }
    return organizationAssets.load(school.getId(), "logo", logo.substring(logo.lastIndexOf('/') + 1));
  }

  @Transactional
  public ApiResponseDto<?> submitEnquiry(String token, PublicFormSubmissionDto request) {
    Organization org = organization(token);
    Map<String, Object> f = extractEnabledFields(formFields(org.getId(), "ENQUIRY_FORM"), request.fields());
    Enquiry e = new Enquiry();
    e.setOrganizationId(org.getId());
    e.setFirstName(resolveFirstNonNullValue(f, "first_name", "firstName", "name"));
    e.setLastName(resolveFirstNonNullValue(f, "last_name", "lastName"));
    e.setPhone(resolveFirstNonNullValue(f, "phone", "mobile"));
    e.setEmail(resolveFirstNonNullValue(f, "email"));
    e.setStudentName(resolveFirstNonNullValue(f, "student_name", "studentName"));
    e.setEnquiryForClass(resolveFirstNonNullValue(f, "enquiry_for_class", "class", "class_name"));
    e.setNotes(resolveFirstNonNullValue(f, "notes", "message"));
    e.setSource(EnquirySource.ONLINE);
    e.setStatus(EnquiryStatus.NEW);
    e.setFormData(f);
    enquiries.save(e);
    return ApiResponseDto.success("Enquiry submitted successfully", new com.ellifo.backend.dto.IdResponseDto(e.getId()));
  }

  @Transactional
  public ApiResponseDto<?> submitAdmission(String token, PublicFormSubmissionDto request) {
    Organization org = organization(token);
    Map<String, Object> f = extractEnabledFields(formFields(org.getId(), "ADMISSION_FORM"), request.fields());
    com.ellifo.backend.entity.Admission a = new com.ellifo.backend.entity.Admission();
    a.setOrganizationId(org.getId());
    a.setFirstName(resolveFirstNonNullValue(f, "first_name", "firstName", "name"));
    a.setLastName(resolveFirstNonNullValue(f, "last_name", "lastName"));
    a.setPhone(resolveFirstNonNullValue(f, "phone", "mobile"));
    a.setEmail(resolveFirstNonNullValue(f, "email"));
    String dateOfBirth = resolveFirstNonNullValue(f, "date_of_birth");
    if (dateOfBirth != null) a.setDateOfBirth(java.time.LocalDate.parse(dateOfBirth));
    a.setGender(resolveFirstNonNullValue(f, "gender"));
    a.setClassApplied(resolveFirstNonNullValue(f, "class_applied", "class", "class_name"));
    a.setNotes(resolveFirstNonNullValue(f, "notes", "message"));
    a.setStatus(AdmissionStatus.PENDING);
    a.setFormData(f);
    a.setSubmittedAt(Instant.now());
    admissions.save(a);
    return ApiResponseDto.success("Admission submitted successfully", new com.ellifo.backend.dto.IdResponseDto(a.getId()));
  }

  private List<Map<String, Object>> formFields(Integer organizationId, String type) {
    return configurations
        .findByOrganization_IdAndConfigType(organizationId, type)
        .or(() -> configurations.findByOrganization_IdAndConfigType(organizationId,
            "ENQUIRY_FORM".equals(type) ? "enquiry_form_config" : "admission_form_config"))
        .filter(configuration -> configuration.isActive())
        .map(
            configuration -> {
              Object configuredFields = configuration.getConfigData().get("fields");
              if (!(configuredFields instanceof List<?> values)) return List.<Map<String, Object>>of();
              return values.stream()
                  .filter(Map.class::isInstance)
                  .map(value -> (Map<String, Object>) value)
                  .toList();
            })
        .orElseGet(
            () -> "ADMISSION_FORM".equals(type)
                ? PublicFormFieldDefaults.admissionFields()
                : PublicFormFieldDefaults.enquiryFields());
  }

  private Map<String, Object> extractEnabledFields(
      List<Map<String, Object>> formFields, Map<String, Object> submittedFields) {
    Map<String, Object> result = new LinkedHashMap<>();
    for (Map<String, Object> field : formFields) {
      if (!Boolean.TRUE.equals(field.get("enabled"))) continue;
      String name = String.valueOf(field.get("name"));
      Object value = submittedFields.get(name);
      if (Boolean.TRUE.equals(field.get("required"))
          && (value == null || String.valueOf(value).isBlank())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, field.get("label") + " is required.");
      }
      if (submittedFields.containsKey(name)) result.put(name, value);
    }
    return result;
  }

  private Organization organization(String token) {
    return organizations
        .findByPublicTokenAndActiveTrueAndDeletedAtIsNull(token)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Public form not found"));
  }

  private Map<String, Object> school(Organization o) {
    return Map.of(
        "id",
        o.getId(),
        "name",
        o.getName(),
        "logo_url",
        Objects.toString(o.getLogoUrl(), ""),
        "slug",
        Objects.toString(o.getSlug(), ""));
  }

  private String resolveFirstNonNullValue(Map<String, Object> fields, String... keys) {
    for (String key : keys) {
      Object value = fields.get(key);
      if (value != null && !String.valueOf(value).isBlank()) return String.valueOf(value).trim();
    }
    return null;
  }
}
