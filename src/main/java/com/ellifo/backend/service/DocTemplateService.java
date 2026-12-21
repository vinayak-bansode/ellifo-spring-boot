package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.DocTemplate;
import com.ellifo.backend.repository.DocTemplateRepository;
import com.ellifo.backend.repository.GeneratedDocumentRepository;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class DocTemplateService {
  private final DocTemplateRepository templateRepository;
  private final GeneratedDocumentRepository generatedDocumentRepository;
  private final CurrentUserService currentUserService;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> listForCurrentOrganization() {
    return list(null, null, "Templates fetched successfully");
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> search(String query) {
    if (query == null || query.isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query is required");
    return list("search", query.trim().toLowerCase(Locale.ROOT), "Templates search completed");
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> byFilter(
      String column, String value, String message) {
    if (!List.of("type", "category", "status", "is_favorite", "is_premium").contains(column))
      throw new IllegalArgumentException("Unsupported template filter");
    return list(column, value, message);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> get(Integer id) {
    return ApiResponseDto.success("Template fetched successfully", map(findVisible(id)));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> create(Map<String, Object> input) {
    DocTemplate template = new DocTemplate();
    template.setTitle(required(input, "title"));
    template.setType(required(input, "type"));
    template.setCategory(required(input, "category"));
    template.setDescription(text(input.get("description")));
    template.setImageUrl(text(input.get("image_url")));
    template.setFavorite(bool(input.get("is_favorite")));
    template.setPremium(bool(input.get("is_premium")));
    template.setStatus(text(input.get("status")) == null ? "ACTIVE" : text(input.get("status")));
    template.setTags(stringList(input.get("tags")));
    template.setDisplayName(text(input.get("display_name")));
    template.setSchemaData(objectMap(input.get("schema_data")));
    template.setOrganizationId(currentUserService.organizationId());
    template.setCreatedBy(String.valueOf(currentUserService.userId()));
    template.setCreatedAt(Instant.now());
    template.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Template created successfully", map(templateRepository.save(template)));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> update(Integer id, Map<String, Object> input) {
    DocTemplate template = requireOwned(id);
    if (input.containsKey("title")) template.setTitle(required(input, "title"));
    if (input.containsKey("type")) template.setType(required(input, "type"));
    if (input.containsKey("category")) template.setCategory(required(input, "category"));
    if (input.containsKey("description")) template.setDescription(text(input.get("description")));
    if (input.containsKey("image_url")) template.setImageUrl(text(input.get("image_url")));
    if (input.containsKey("is_favorite")) template.setFavorite(bool(input.get("is_favorite")));
    if (input.containsKey("is_premium")) template.setPremium(bool(input.get("is_premium")));
    if (input.containsKey("status")) template.setStatus(text(input.get("status")));
    if (input.containsKey("tags")) template.setTags(stringList(input.get("tags")));
    if (input.containsKey("display_name")) template.setDisplayName(text(input.get("display_name")));
    if (input.containsKey("schema_data"))
      template.setSchemaData(objectMap(input.get("schema_data")));
    template.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Template updated successfully", map(templateRepository.save(template)));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> toggleFavorite(Integer id) {
    DocTemplate template = requireOwned(id);
    template.setFavorite(!Boolean.TRUE.equals(template.getFavorite()));
    template.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Template favorite status toggled successfully", map(templateRepository.save(template)));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> delete(Integer id) {
    DocTemplate template = requireOwned(id);
    generatedDocumentRepository
        .findAllByOrganizationIdAndTemplateId(currentUserService.organizationId(), id)
        .forEach(document -> document.setTemplateId(null));
    templateRepository.delete(template);
    return ApiResponseDto.success("Template deleted successfully", Map.of("id", id));
  }

  @Transactional(readOnly = true)
  public byte[] download(String filename) {
    if (filename == null || !filename.matches("[A-Za-z0-9._-]+") || filename.contains(".."))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filename");
    ClassPathResource file = new ClassPathResource("uploads/xlsx/" + filename);
    if (!file.exists()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    try (var input = file.getInputStream()) {
      return input.readAllBytes();
    } catch (java.io.IOException ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Download failed");
    }
  }

  private ApiResponseDto<List<Map<String, Object>>> list(
      String field, String value, String message) {
    Integer org = currentUserService.organizationId();
    List<DocTemplate> templates =
        templateRepository.findAllByOrganizationIdIsNullOrOrganizationId(org).stream()
            .filter(t -> t.getStatus() == null || !"INACTIVE".equalsIgnoreCase(t.getStatus()))
            .filter(t -> matches(t, field, value))
            .sorted(
                Comparator.comparing(
                    DocTemplate::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
    List<Map<String, Object>> data = templates.stream().map(this::map).toList();
    return ApiResponseDto.success(message, data).withExtra("count", data.size());
  }

  private boolean matches(DocTemplate t, String field, String value) {
    if (field == null) return true;
    if ("search".equals(field))
      return contains(t.getTitle(), value)
          || contains(t.getDescription(), value)
          || contains(t.getDisplayName(), value);
    return switch (field) {
      case "type" -> Objects.equals(t.getType(), value);
      case "category" -> Objects.equals(t.getCategory(), value);
      case "status" -> Objects.equals(t.getStatus(), value);
      case "is_favorite" ->
          Objects.equals(Boolean.toString(Boolean.TRUE.equals(t.getFavorite())), value);
      case "is_premium" ->
          Objects.equals(Boolean.toString(Boolean.TRUE.equals(t.getPremium())), value);
      default -> true;
    };
  }

  private boolean contains(String source, String needle) {
    return source != null && source.toLowerCase(Locale.ROOT).contains(needle);
  }

  private DocTemplate findVisible(Integer id) {
    Integer org = currentUserService.organizationId();
    return templateRepository
        .findById(id)
        .filter(t -> t.getOrganizationId() == null || Objects.equals(t.getOrganizationId(), org))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found"));
  }

  private DocTemplate requireOwned(Integer id) {
    return templateRepository
        .findByIdAndOrganizationId(id, currentUserService.organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found"));
  }

  private Map<String, Object> map(DocTemplate t) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", t.getId());
    row.put("title", t.getTitle());
    row.put("description", t.getDescription());
    row.put("image_url", t.getImageUrl());
    row.put("type", t.getType());
    row.put("favorite", Boolean.TRUE.equals(t.getFavorite()));
    row.put("is_favorite", Boolean.TRUE.equals(t.getFavorite()));
    row.put("premium", Boolean.TRUE.equals(t.getPremium()));
    row.put("category", t.getCategory());
    row.put("status", t.getStatus());
    row.put("tags", t.getTags() == null ? List.of() : t.getTags());
    row.put("createdBy", t.getCreatedBy());
    row.put("display_name", t.getDisplayName());
    row.put("schema_data", t.getSchemaData() == null ? Map.of() : t.getSchemaData());
    row.put("createdAt", t.getCreatedAt());
    row.put("updatedAt", t.getUpdatedAt());
    return row;
  }

  private String required(Map<String, Object> input, String key) {
    String value = text(input.get(key));
    if (value == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " is required");
    return value;
  }

  private String text(Object value) {
    return value == null || value.toString().isBlank() ? null : value.toString().trim();
  }

  private boolean bool(Object value) {
    return value instanceof Boolean b && b;
  }

  private List<String> stringList(Object value) {
    if (!(value instanceof Collection<?> values)) return List.of();
    return values.stream().map(Object::toString).toList();
  }

  private Map<String, Object> objectMap(Object value) {
    if (!(value instanceof Map<?, ?> values)) return Map.of();
    Map<String, Object> result = new LinkedHashMap<>();
    values.forEach((k, v) -> result.put(String.valueOf(k), v));
    return result;
  }
}
