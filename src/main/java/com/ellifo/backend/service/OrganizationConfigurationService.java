package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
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

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> filters) {
    permissionEvaluator.require(
        SecurityContextHolder.getContext().getAuthentication(), "VIEW_ORG_CONFIG", false);
    Integer org = currentUserService.organizationId();
    List<Map<String, Object>> data =
        repository.findAllByOrganization_Id(org).stream()
            .filter(
                c ->
                    filters.get("config_type") == null
                        || c.getConfigType().equals(filters.get("config_type")))
            .filter(
                c ->
                    filters.get("is_active") == null
                        || c.isActive() == Boolean.parseBoolean(filters.get("is_active")))
            .map(this::map)
            .toList();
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
        : ApiResponseDto.success("Configuration retrieved successfully", map(c.get()));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> getById(Integer id) {
    return ApiResponseDto.success(map(require(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> b) {
    String type = text(b.get("config_type"));
    Map<String, Object> data = object(b.get("config_data"));
    if (type == null || data == null) throw bad("config_type and config_data are required");
    Integer org = currentUserService.organizationId();
    if (repository.findByOrganization_IdAndConfigType(org, type).isPresent())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Configuration type already exists");
    OrganizationConfiguration c = new OrganizationConfiguration();
    c.setOrganization(
        currentUserService.requireUser(currentUserService.userId()).getOrganization());
    c.setConfigType(type);
    c.setConfigData(data);
    c.setDescription(text(b.get("description")));
    c.setActive(true);
    c.setCreatedBy(currentUserService.userId());
    c.setCreatedAt(Instant.now());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Configuration created successfully", map(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> b) {
    OrganizationConfiguration c = require(id);
    if (b.containsKey("config_type")) c.setConfigType(text(b.get("config_type")));
    if (b.containsKey("config_data")) c.setConfigData(object(b.get("config_data")));
    if (b.containsKey("description")) c.setDescription(text(b.get("description")));
    if (b.containsKey("is_active"))
      c.setActive(Boolean.parseBoolean(String.valueOf(b.get("is_active"))));
    c.setUpdatedBy(currentUserService.userId());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Configuration updated successfully", map(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> upsert(String type, Map<String, Object> b) {
    Map<String, Object> data = object(b.get("config_data"));
    if (data == null) throw bad("config_data is required");
    Integer org = currentUserService.organizationId();
    OrganizationConfiguration c =
        repository
            .findByOrganization_IdAndConfigType(org, type)
            .orElseGet(
                () -> {
                  OrganizationConfiguration n = new OrganizationConfiguration();
                  n.setOrganization(
                      currentUserService
                          .requireUser(currentUserService.userId())
                          .getOrganization());
                  n.setConfigType(type);
                  n.setActive(true);
                  n.setCreatedBy(currentUserService.userId());
                  n.setCreatedAt(Instant.now());
                  return n;
                });
    c.setConfigData(data);
    if (b.containsKey("description")) c.setDescription(text(b.get("description")));
    c.setUpdatedBy(currentUserService.userId());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Configuration saved successfully", map(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> setActive(Object rawId, boolean active) {
    Integer id = integer(rawId);
    if (id == null) throw bad("Configuration id is required");
    OrganizationConfiguration c = require(id);
    c.setActive(active);
    c.setUpdatedBy(currentUserService.userId());
    c.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        active ? "Configuration turned on" : "Configuration turned off", map(repository.save(c)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    OrganizationConfiguration c = require(id);
    repository.delete(c);
    return ApiResponseDto.success("Configuration deleted successfully", Map.of("id", id));
  }

  private OrganizationConfiguration require(Integer id) {
    return repository
        .findByIdAndOrganization_Id(id, currentUserService.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Configuration not found"));
  }

  private Map<String, Object> map(OrganizationConfiguration c) {
    Map<String, Object> d = new LinkedHashMap<>();
    d.put("id", c.getId());
    d.put("organization_id", c.getOrganization().getId());
    d.put("config_type", c.getConfigType());
    d.put("config_data", c.getConfigData());
    d.put("description", c.getDescription());
    d.put("is_active", c.isActive());
    d.put("created_by", c.getCreatedBy());
    d.put("updated_by", c.getUpdatedBy());
    d.put("created_at", c.getCreatedAt());
    d.put("updated_at", c.getUpdatedAt());
    return d;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> object(Object v) {
    return v instanceof Map<?, ?> ? (Map<String, Object>) v : null;
  }

  private String text(Object v) {
    return v == null || String.valueOf(v).isBlank() ? null : String.valueOf(v).trim();
  }

  private Integer integer(Object v) {
    try {
      return v == null ? null : Integer.valueOf(String.valueOf(v));
    } catch (Exception e) {
      return null;
    }
  }

  private ResponseStatusException bad(String m) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
  }
}
