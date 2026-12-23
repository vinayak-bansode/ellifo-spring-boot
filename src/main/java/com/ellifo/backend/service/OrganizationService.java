package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.OrganizationUpdateRequestDto;
import com.ellifo.backend.dto.OrganizationResponseDto;
import com.ellifo.backend.dto.OrganizationPublicTokenResponseDto;
import com.ellifo.backend.dto.OrganizationAssetResponseDto;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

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
    return academicYearRepository
        .findByIdAndOrganization_Id(id, organizationId)
        .orElseThrow(
            () -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Academic year not found"));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<OrganizationResponseDto>> listForOrganization(Integer organizationId) {
    Organization organization = requireOrganization(organizationId);
    List<OrganizationResponseDto> organizations = List.of(toResponse(organization));
    return ApiResponseDto.success("Organizations retrieved successfully", organizations)
        .withExtra("count", organizations.size())
        .withExtra("organizations", organizations);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<OrganizationResponseDto> getCurrent(Integer organizationId) {
    Organization organization = requireOrganization(organizationId);
    OrganizationResponseDto data = toResponse(organization);
    return ApiResponseDto.success("Organization retrieved successfully", data)
        .withExtra("organization", data);
  }

  @Transactional
  public ApiResponseDto<OrganizationResponseDto> update(
      Integer organizationId, OrganizationUpdateRequestDto input) {
    Organization organization = requireOrganization(organizationId);
    if (input.getName() != null) organization.setName(input.getName().trim());
    if (input.getEmail() != null) organization.setEmail(input.getEmail().trim());
    if (input.getPhone() != null) organization.setPhone(input.getPhone().trim());
    if (input.getWebsite() != null) organization.setWebsite(input.getWebsite().trim());
    if (input.getAddress() != null) organization.setAddress(input.getAddress().trim());
    if (input.getCity() != null) organization.setCity(input.getCity().trim());
    if (input.getState() != null) organization.setState(input.getState().trim());
    if (input.getCountry() != null) organization.setCountry(input.getCountry().trim());
    if (input.getPostalCode() != null) organization.setPostalCode(input.getPostalCode().trim());
    if (input.getOrganizationType() != null) organization.setOrganizationType(input.getOrganizationType().trim());
    if (input.getUdiseCode() != null) organization.setUdiseCode(input.getUdiseCode().trim());
    if (input.getAffiliationNumber() != null) organization.setAffiliationNumber(input.getAffiliationNumber().trim());
    if (input.getGstNumber() != null) organization.setGstNumber(input.getGstNumber().trim());
    if (input.getPanNumber() != null) organization.setPanNumber(input.getPanNumber().trim());
    if (input.getDescription() != null) organization.setDescription(input.getDescription().trim());
    OrganizationResponseDto data = toResponse(organizationRepository.save(organization));
    return ApiResponseDto.success("Organization updated successfully", data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<OrganizationPublicTokenResponseDto> publicToken(Integer organizationId, String baseUrl) {
    Organization organization = requireOrganization(organizationId);
    if (organization.getPublicToken() == null || organization.getPublicToken().isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Organization public token is missing");
    }
    return tokenResponse(
        organization.getPublicToken(), baseUrl, "Public token retrieved successfully");
  }

  @Transactional
  public ApiResponseDto<OrganizationPublicTokenResponseDto> regeneratePublicToken(
      Integer organizationId, String baseUrl) {
    Organization organization = requireOrganization(organizationId);
    organization.setPublicToken(UUID.randomUUID().toString());
    organizationRepository.save(organization);
    return tokenResponse(
        organization.getPublicToken(),
        baseUrl,
        "Public token regenerated. Previous links are now invalid.");
  }

  @Transactional
  public ApiResponseDto<OrganizationAssetResponseDto> uploadAsset(
      Integer organizationId, String type, MultipartFile file) {
    Organization organization = requireOrganization(organizationId);
    String filename = assetStorageService.store(organizationId, type, file);
    String url = "/api/organizations/assets/" + type + "/" + filename;
    if ("logo".equals(type))
      organization.setLogoUrl(url);
    else
      organization.setStampUrl(url);
    organizationRepository.save(organization);
    return ApiResponseDto.success(
        "Organization " + type + " uploaded successfully",
        new OrganizationAssetResponseDto(url, organizationId + "/" + type + "/" + filename));
  }

  public Organization requireOrganization(Integer organizationId) {
    return organizationRepository
        .findById(organizationId)
        .filter(Organization::isActive)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
  }

  private ApiResponseDto<OrganizationPublicTokenResponseDto> tokenResponse(
      String token, String baseUrl, String message) {
    String root = baseUrl == null ? "http://localhost:3000" : baseUrl.replaceAll("/$", "");
    String api = root.endsWith("/api") ? root : root + "/api";
    OrganizationPublicTokenResponseDto data = new OrganizationPublicTokenResponseDto(
        token,
        api + "/public/enquiry/" + token + "/form",
        api + "/public/admission/" + token + "/form");
    return ApiResponseDto.success(message, data);
  }

  private OrganizationResponseDto toResponse(Organization organization) {
    return new OrganizationResponseDto(
        organization.getId(),
        organization.getName(),
        organization.getSlug(),
        organization.getEmail(),
        organization.getPhone(),
        organization.getWebsite(),
        organization.getAddress(),
        organization.getCity(),
        organization.getState(),
        organization.getCountry(),
        organization.getPostalCode(),
        organization.getOrganizationType(),
        organization.getUdiseCode(),
        organization.getAffiliationNumber(),
        organization.getGstNumber(),
        organization.getPanNumber(),
        organization.getLogoUrl(),
        organization.getStampUrl(),
        organization.getPrincipalSignatureUrl(),
        organization.getDescription(),
        organization.isActive(),
        organization.getTrial(),
        organization.getTrialEndsAt(),
        organization.getSubscriptionStatus(),
        organization.getCurrentAcademicYear() == null
            ? null : organization.getCurrentAcademicYear().getId(),
        organization.getExtraData(),
        organization.getFeatures(),
        organization.getCreatedAt(),
        organization.getUpdatedAt());
  }
}
