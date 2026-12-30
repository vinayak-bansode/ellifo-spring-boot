package com.ellifo.backend.service;

import static com.ellifo.backend.exception.ApiErrors.*;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.OrganizationConfigurationListQueryDto;
import com.ellifo.backend.dto.OrganizationConfigurationRequestDto;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import com.ellifo.backend.entity.Organization;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class OrganizationConfigurationService {
  private final OrganizationConfigurationRepository repository;
  private final CurrentUserService currentUserService;
  private final PermissionEvaluator permissionEvaluator;
  private final ObjectMapper objectMapper;
  private final EntityManager entityManager;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(OrganizationConfigurationListQueryDto filters) {
    permissionEvaluator.require(
        SecurityContextHolder.getContext().getAuthentication(), "VIEW_ORG_CONFIG", false);
    Integer org = currentUserService.organizationId();
    List<OrganizationConfiguration> rows;
    if (filters.getConfigType() != null && filters.getActive() != null)
      rows = repository.findAllByOrganization_IdAndConfigTypeAndActive(
          org, filters.getConfigType(), filters.getActive());
    else if (filters.getConfigType() != null)
      rows = repository.findAllByOrganization_IdAndConfigType(org, filters.getConfigType());
    else if (filters.getActive() != null)
      rows = repository.findAllByOrganization_IdAndActive(org, filters.getActive());
    else rows = repository.findAllByOrganization_Id(org);
    List<Map<String, Object>> data = rows.stream().map(this::toOrganizationConfigurationResponse).toList();
    return ApiResponseDto.success("Configurations retrieved successfully", data)
        .withExtra("count", data.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> getByType(String type) {
    if (!"weekday_config".equals(type))
      permissionEvaluator.require(
          SecurityContextHolder.getContext().getAuthentication(), "VIEW_ORG_CONFIG", false);
    var c =
        repository.findByOrganization_IdAndConfigType(currentUserService.organizationId(), type);
    return c.isEmpty()
        ? ApiResponseDto.success("Configuration with type '" + type + "' not found", null)
        : ApiResponseDto.success("Configuration retrieved successfully", toOrganizationConfigurationResponse(c.get()));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> getById(Integer id) {
    return ApiResponseDto.success(toOrganizationConfigurationResponse(requireOrganizationConfiguration(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(OrganizationConfigurationRequestDto b) {
    String type = java.util.Objects.toString(b.getConfigType(), null);
    Object data = convertJsonNodeToMap(b.getConfigData());
    Integer org = currentUserService.organizationId();
    if (repository.findByOrganization_IdAndConfigType(org, type).isPresent())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Configuration type already exists");
    OrganizationConfiguration c = new OrganizationConfiguration();
    c.setOrganization(entityManager.getReference(Organization.class, org));
    c.setConfigType(type);
    c.setConfigData(data);
    c.setDescription(java.util.Objects.toString(b.getDescription(), null));
    c.setActive(true);
    c.setCreatedBy(currentUserService.userId());
    c.setCreatedAt(Instant.now());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Configuration created successfully", toOrganizationConfigurationResponse(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, OrganizationConfigurationRequestDto b) {
    OrganizationConfiguration c = requireOrganizationConfiguration(id);
    if (b.getConfigType() != null) c.setConfigType(java.util.Objects.toString(b.getConfigType(), null));
    if (b.getConfigData() != null) c.setConfigData(convertJsonNodeToMap(b.getConfigData()));
    if (b.getDescription() != null) c.setDescription(java.util.Objects.toString(b.getDescription(), null));
    if (b.getActive() != null) c.setActive(b.getActive());
    c.setUpdatedBy(currentUserService.userId());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Configuration updated successfully", toOrganizationConfigurationResponse(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> upsert(String type, OrganizationConfigurationRequestDto b) {
    Object data = convertJsonNodeToMap(b.getConfigData());
    Integer org = currentUserService.organizationId();
    OrganizationConfiguration c =
        repository
            .findByOrganization_IdAndConfigType(org, type)
            .orElseGet(
                () -> {
                  OrganizationConfiguration n = new OrganizationConfiguration();
                  n.setOrganization(entityManager.getReference(Organization.class, org));
                  n.setConfigType(type);
                  n.setActive(true);
                  n.setCreatedBy(currentUserService.userId());
                  n.setCreatedAt(Instant.now());
                  return n;
                });
    c.setConfigData(data);
    if (b.getActive() != null) c.setActive(b.getActive());
    if (b.getDescription() != null) c.setDescription(java.util.Objects.toString(b.getDescription(), null));
    c.setUpdatedBy(currentUserService.userId());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Configuration saved successfully", toOrganizationConfigurationResponse(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> setActive(Integer id, boolean active) {
    OrganizationConfiguration c = requireOrganizationConfiguration(id);
    c.setActive(active);
    c.setUpdatedBy(currentUserService.userId());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        active ? "Configuration turned on" : "Configuration turned off", toOrganizationConfigurationResponse(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    OrganizationConfiguration c = requireOrganizationConfiguration(id);
    repository.delete(c);
    return ApiResponseDto.success("Configuration deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  private OrganizationConfiguration requireOrganizationConfiguration(Integer id) {
    return repository
        .findByIdAndOrganization_Id(id, currentUserService.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Configuration not found"));
  }

  private Map<String, Object> toOrganizationConfigurationResponse(OrganizationConfiguration c) {
    Map<String, Object> d = new LinkedHashMap<>();
    d.put("id", c.getId());
    d.put("organization_id", c.getOrganization().getId());
    d.put("config_type", c.getConfigType());
    d.put("config_data", c.getRawConfigData());
    d.put("description", c.getDescription());
    d.put("is_active", c.isActive());
    d.put("created_by", c.getCreatedBy());
    d.put("updated_by", c.getUpdatedBy());
    d.put("created_at", c.getCreatedAt());
    d.put("updated_at", c.getUpdatedAt());
    return d;
  }

  private Object convertJsonNodeToMap(com.fasterxml.jackson.databind.JsonNode value) {
    return value == null || value.isNull()
        ? null
        : objectMapper.convertValue(value, new com.fasterxml.jackson.core.type.TypeReference<>() {});
  }


}
