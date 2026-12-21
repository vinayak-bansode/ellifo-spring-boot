package com.ellifo.backend.service;

import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.dto.ApiResponseDto;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrganizationService {
    private final OrganizationRepository organizationRepository;
    private final AcademicYearRepository academicYearRepository;
    private final OrganizationAssetStorageService assetStorageService;

    public Optional<Organization> findActive(Integer id) {
        if (id == null)
            return Optional.empty();
        return organizationRepository.findById(id).filter(Organization::isActive);
    }

    public AcademicYear findAcademicYear(Integer id, Integer organizationId) {
        return academicYearRepository.findByIdAndOrganization_Id(id, organizationId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Academic year not found"));
    }

    @Transactional(readOnly = true)
    public Integer currentAcademicYearId(Integer organizationId) {
        return findActive(organizationId)
                .map(Organization::getCurrentAcademicYear)
                .map(AcademicYear::getId)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> listForOrganization(Integer organizationId) {
        Organization organization = requireOrganization(organizationId);
        List<Map<String, Object>> organizations = List.of(toMap(organization));
        return ApiResponseDto.success("Organizations retrieved successfully", organizations)
                .withExtra("count", organizations.size()).withExtra("organizations", organizations);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> getCurrent(Integer organizationId) {
        Organization organization = requireOrganization(organizationId);
        Map<String, Object> data = toMap(organization);
        return ApiResponseDto.success("Organization retrieved successfully", data).withExtra("organization", data);
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> update(Integer organizationId, Map<String, Object> input) {
        Organization organization = requireOrganization(organizationId);
        setText(input, "name", organization::setName);
        setText(input, "email", organization::setEmail);
        setText(input, "phone", organization::setPhone);
        setText(input, "website", organization::setWebsite);
        setText(input, "address", organization::setAddress);
        setText(input, "city", organization::setCity);
        setText(input, "state", organization::setState);
        setText(input, "country", organization::setCountry);
        setText(input, "postal_code", organization::setPostalCode);
        setText(input, "organization_type", organization::setOrganizationType);
        setText(input, "udise_code", organization::setUdiseCode);
        setText(input, "affiliation_number", organization::setAffiliationNumber);
        setText(input, "gst_number", organization::setGstNumber);
        setText(input, "pan_number", organization::setPanNumber);
        setText(input, "description", organization::setDescription);
        Map<String, Object> data = toMap(organizationRepository.save(organization));
        return ApiResponseDto.success("Organization updated successfully", data);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> publicToken(Integer organizationId, String baseUrl) {
        Organization organization = requireOrganization(organizationId);
        if (organization.getPublicToken() == null || organization.getPublicToken().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Organization public token is missing");
        }
        return tokenResponse(organization.getPublicToken(), baseUrl, "Public token retrieved successfully");
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> regeneratePublicToken(Integer organizationId, String baseUrl) {
        Organization organization = requireOrganization(organizationId);
        organization.setPublicToken(UUID.randomUUID().toString());
        organizationRepository.save(organization);
        return tokenResponse(organization.getPublicToken(), baseUrl,
                "Public token regenerated. Previous links are now invalid.");
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> uploadAsset(Integer organizationId, String type, MultipartFile file) {
        Organization organization = requireOrganization(organizationId);
        String filename = assetStorageService.store(organizationId, type, file);
        String url = "/api/organizations/assets/" + type + "/" + filename;
        if ("logo".equals(type)) organization.setLogoUrl(url);
        else organization.setStampUrl(url);
        organizationRepository.save(organization);
        return ApiResponseDto.success("Organization " + type + " uploaded successfully",
                Map.of("url", url, "key", organizationId + "/" + type + "/" + filename));
    }

    public Organization requireOrganization(Integer organizationId) {
        return organizationRepository.findById(organizationId)
                .filter(Organization::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }

    private ApiResponseDto<Map<String, Object>> tokenResponse(String token, String baseUrl, String message) {
        String root = baseUrl == null ? "http://localhost:3000" : baseUrl.replaceAll("/$", "");
        String api = root.endsWith("/api") ? root : root + "/api";
        Map<String, Object> data = Map.of("public_token", token,
                "enquiry_url", api + "/public/enquiry/" + token + "/form",
                "admission_url", api + "/public/admission/" + token + "/form");
        return ApiResponseDto.success(message, data);
    }

    private Map<String, Object> toMap(Organization organization) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", organization.getId()); data.put("name", organization.getName());
        data.put("slug", organization.getSlug()); data.put("email", organization.getEmail());
        data.put("phone", organization.getPhone()); data.put("website", organization.getWebsite());
        data.put("address", organization.getAddress()); data.put("city", organization.getCity());
        data.put("state", organization.getState()); data.put("country", organization.getCountry());
        data.put("postal_code", organization.getPostalCode()); data.put("organization_type", organization.getOrganizationType());
        data.put("udise_code", organization.getUdiseCode()); data.put("affiliation_number", organization.getAffiliationNumber());
        data.put("gst_number", organization.getGstNumber()); data.put("pan_number", organization.getPanNumber());
        data.put("logo_url", organization.getLogoUrl()); data.put("stamp_url", organization.getStampUrl());
        data.put("principal_signature_url", organization.getPrincipalSignatureUrl());
        data.put("description", organization.getDescription()); data.put("is_active", organization.isActive());
        data.put("is_trial", organization.getTrial()); data.put("trial_ends_at", organization.getTrialEndsAt());
        data.put("subscription_status", organization.getSubscriptionStatus());
        data.put("current_academic_year_id", organization.getCurrentAcademicYear() == null ? null : organization.getCurrentAcademicYear().getId());
        data.put("extra_data", organization.getExtraData()); data.put("features", organization.getFeatures());
        data.put("created_at", organization.getCreatedAt()); data.put("updated_at", organization.getUpdatedAt());
        return data;
    }

    private void setText(Map<String, Object> input, String key, java.util.function.Consumer<String> setter) {
        Object value = input.get(key);
        if (value instanceof String text) setter.accept(text.trim());
    }
}
