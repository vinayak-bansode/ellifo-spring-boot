package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.PublicFormSubmissionDto;
import com.ellifo.backend.entity.Enquiry;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.ContactEnquiry;
import com.ellifo.backend.repository.AdmissionRepository;
import com.ellifo.backend.repository.ContactEnquiryRepository;
import com.ellifo.backend.repository.EnquiryRepository;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PublicPortalService {
    private final OrganizationRepository organizations;
    private final OrganizationConfigurationRepository configurations;
    private final EnquiryRepository enquiries;
    private final AdmissionRepository admissions;
    private final ContactEnquiryRepository contactEnquiries;

    @Transactional
    public ApiResponseDto<?> submitContact(Map<String, Object> request) {
        ContactEnquiry enquiry = new ContactEnquiry();
        enquiry.setName(value(request, "name"));
        enquiry.setEmail(value(request, "email"));
        enquiry.setPhone(value(request, "phone"));
        enquiry.setSubject(value(request, "subject"));
        enquiry.setMessage(value(request, "message"));
        enquiry.setOrganizationName(value(request, "organization_name"));
        enquiry.setCity(value(request, "city"));
        enquiry.setAddress(value(request, "address"));
        enquiry.setMapsUrl(value(request, "maps_url"));
        enquiry.setSource(Objects.requireNonNullElse(value(request, "source"), "website"));
        enquiry.setStatus("NEW");
        Object extra = request.get("extra_data");
        if (extra instanceof Map<?, ?> values) {
            Map<String, Object> normalized = new LinkedHashMap<>();
            values.forEach((key, value) -> { if (key != null) normalized.put(key.toString(), value); });
            enquiry.setExtraData(normalized);
        }
        if (enquiry.getName() == null || enquiry.getName().length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid name is required");
        }
        if (enquiry.getEmail() == null && enquiry.getPhone() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email or phone is required");
        }
        contactEnquiries.save(enquiry);
        return ApiResponseDto.success("Contact enquiry submitted successfully", Map.of("id", enquiry.getId()));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> resolveTenant(String slug) {
        Organization organization = organizations.findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "School not found"));
        return ApiResponseDto.success("School resolved successfully", null).withExtra("school", school(organization));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> form(String token, String type) {
        Organization organization = organization(token);
        Map<String, Object> config = configurations.findByOrganization_IdAndConfigType(organization.getId(), type)
                .filter(c -> c.isActive()).map(c -> c.getConfigData()).orElse(Map.of("fields", List.of()));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("organization", school(organization));
        data.put("fields", config.getOrDefault("fields", List.of()));
        data.put("config", config);
        return ApiResponseDto.success("Form retrieved successfully", data);
    }

    @Transactional
    public ApiResponseDto<?> submitEnquiry(String token, PublicFormSubmissionDto request) {
        Organization org = organization(token);
        Map<String, Object> f = request.fields();
        Enquiry e = new Enquiry();
        e.setOrganizationId(org.getId());
        e.setFirstName(value(f, "first_name", "firstName", "name"));
        e.setLastName(value(f, "last_name", "lastName"));
        e.setPhone(value(f, "phone", "mobile"));
        e.setEmail(value(f, "email"));
        e.setStudentName(value(f, "student_name", "studentName"));
        e.setEnquiryForClass(value(f, "enquiry_for_class", "class", "class_name"));
        e.setNotes(value(f, "notes", "message"));
        e.setSource("ONLINE"); e.setStatus("NEW"); e.setFormData(f);
        if (e.getFirstName() == null || e.getPhone() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "first_name and phone are required");
        enquiries.save(e);
        return ApiResponseDto.success("Enquiry submitted successfully", Map.of("id", e.getId()));
    }

    @Transactional
    public ApiResponseDto<?> submitAdmission(String token, PublicFormSubmissionDto request) {
        Organization org = organization(token);
        Map<String, Object> f = request.fields();
        com.ellifo.backend.entity.Admission a = new com.ellifo.backend.entity.Admission();
        a.setOrganizationId(org.getId());
        a.setFirstName(value(f, "first_name", "firstName", "name"));
        a.setLastName(value(f, "last_name", "lastName"));
        a.setPhone(value(f, "phone", "mobile")); a.setEmail(value(f, "email"));
        a.setGender(value(f, "gender")); a.setClassApplied(value(f, "class_applied", "class", "class_name"));
        a.setNotes(value(f, "notes", "message")); a.setStatus("PENDING"); a.setFormData(f); a.setSubmittedAt(Instant.now());
        if (a.getFirstName() == null || a.getPhone() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "first_name and phone are required");
        admissions.save(a);
        return ApiResponseDto.success("Admission submitted successfully", Map.of("id", a.getId()));
    }

    private Organization organization(String token) {
        return organizations.findByPublicTokenAndActiveTrueAndDeletedAtIsNull(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Public form not found"));
    }
    private Map<String, Object> school(Organization o) {
        return Map.of("id", o.getId(), "name", o.getName(), "logo_url", Objects.toString(o.getLogoUrl(), ""),
                "slug", Objects.toString(o.getSlug(), ""));
    }
    private String value(Map<String, Object> fields, String... keys) {
        for (String key : keys) { Object value = fields.get(key); if (value != null && !String.valueOf(value).isBlank()) return String.valueOf(value).trim(); }
        return null;
    }
}
