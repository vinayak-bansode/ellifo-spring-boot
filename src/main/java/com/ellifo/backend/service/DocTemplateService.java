package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.DocTemplateResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.dto.DocTemplateRequestDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ellifo.backend.entity.DocTemplate;
import com.ellifo.backend.repository.DocTemplateRepository;
import com.ellifo.backend.repository.GeneratedDocumentRepository;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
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
  private final ObjectMapper objectMapper;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<DocTemplateResponseDto>> listForCurrentOrganization() {
    return queryTemplates(null, null, "Templates fetched successfully");
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<DocTemplateResponseDto>> search(String query) {
    return queryTemplates("search", query.toLowerCase(Locale.ROOT), "Templates search completed");
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<DocTemplateResponseDto>> byFilter(
      String column, String value, String message) {
    if (!List.of("type", "category", "status", "is_favorite", "is_premium").contains(column))
      throw new IllegalArgumentException("Unsupported template filter");
    return queryTemplates(column, value, message);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<DocTemplateResponseDto> get(Integer id) {
    return ApiResponseDto.success("Template fetched successfully", toDocTemplateResponse(findVisible(id)));
  }

  @Transactional
  public ApiResponseDto<DocTemplateResponseDto> create(DocTemplateRequestDto input) {
    DocTemplate template = new DocTemplate();
    template.setTitle(input.getTitle());
    template.setType(input.getType());
    template.setCategory(input.getCategory());
    template.setDescription(java.util.Objects.toString(input.getDescription(), null));
    template.setImageUrl(java.util.Objects.toString(input.getImageUrl(), null));
    template.setFavorite(Boolean.TRUE.equals(input.getFavorite()));
    template.setPremium(Boolean.TRUE.equals(input.getPremium()));
    template.setStatus(java.util.Objects.toString(input.getStatus(), null) == null ? "ACTIVE" : java.util.Objects.toString(input.getStatus(), null));
    template.setTags(input.getTags());
    template.setDisplayName(java.util.Objects.toString(input.getDisplayName(), null));
    template.setSchemaData(jsonObject(input.getSchemaData()));
    template.setOrganizationId(currentUserService.organizationId());
    template.setCreatedBy(String.valueOf(currentUserService.userId()));
    template.setCreatedAt(Instant.now());
    template.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Template created successfully", toDocTemplateResponse(templateRepository.save(template)));
  }

  @Transactional
  public ApiResponseDto<DocTemplateResponseDto> update(Integer id, DocTemplateRequestDto input) {
    DocTemplate template = requireOwned(id);
    if (input.getTitle() != null) template.setTitle(input.getTitle());
    if (input.getType() != null) template.setType(input.getType());
    if (input.getCategory() != null) template.setCategory(input.getCategory());
    if (input.getDescription() != null) template.setDescription(java.util.Objects.toString(input.getDescription(), null));
    if (input.getImageUrl() != null) template.setImageUrl(java.util.Objects.toString(input.getImageUrl(), null));
    if (input.getFavorite() != null) template.setFavorite(input.getFavorite());
    if (input.getPremium() != null) template.setPremium(input.getPremium());
    if (input.getStatus() != null) template.setStatus(java.util.Objects.toString(input.getStatus(), null));
    if (input.getTags() != null) template.setTags(input.getTags());
    if (input.getDisplayName() != null) template.setDisplayName(java.util.Objects.toString(input.getDisplayName(), null));
    if (input.getSchemaData() != null) template.setSchemaData(jsonObject(input.getSchemaData()));
    template.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Template updated successfully", toDocTemplateResponse(templateRepository.save(template)));
  }

  @Transactional
  public ApiResponseDto<DocTemplateResponseDto> toggleFavorite(Integer id) {
    DocTemplate template = requireOwned(id);
    template.setFavorite(!Boolean.TRUE.equals(template.getFavorite()));
    template.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Template favorite status toggled successfully", toDocTemplateResponse(templateRepository.save(template)));
  }

  @Transactional
  public ApiResponseDto<IdResponseDto> delete(Integer id) {
    DocTemplate template = requireOwned(id);
    generatedDocumentRepository
        .findAllByOrganizationIdAndTemplateId(currentUserService.organizationId(), id)
        .forEach(document -> document.setTemplateId(null));
    templateRepository.delete(template);
    return ApiResponseDto.success("Template deleted successfully", new IdResponseDto(id));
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

  private ApiResponseDto<List<DocTemplateResponseDto>> queryTemplates(
      String field, String value, String message) {
    Integer org = currentUserService.organizationId();
    Specification<DocTemplate> specification = (root, query, builder) ->
        builder.or(builder.isNull(root.get("organizationId")), builder.equal(root.get("organizationId"), org));
    specification = specification.and((root, query, builder) ->
        builder.or(builder.isNull(root.get("status")), builder.notEqual(builder.upper(root.get("status")), "INACTIVE")));
    if (field != null && value != null) {
      specification = specification.and((root, query, builder) -> switch (field) {
        case "search" -> {
          String pattern = "%" + value.toLowerCase(Locale.ROOT) + "%";
          yield builder.or(
              builder.like(builder.lower(root.get("title")), pattern),
              builder.like(builder.lower(root.get("description")), pattern),
              builder.like(builder.lower(root.get("displayName")), pattern));
        }
        case "type" -> builder.equal(root.get("type"), value);
        case "category" -> builder.equal(root.get("category"), value);
        case "status" -> builder.equal(root.get("status"), value);
        case "is_favorite" -> builder.equal(root.get("favorite"), Boolean.valueOf(value));
        case "is_premium" -> builder.equal(root.get("premium"), Boolean.valueOf(value));
        default -> builder.conjunction();
      });
    }
    List<DocTemplate> templates = templateRepository.findAll(specification,
        Sort.by(Sort.Order.desc("createdAt").nullsLast()));
    List<DocTemplateResponseDto> data = templates.stream().map(this::toDocTemplateResponse).toList();
    return ApiResponseDto.success(message, data).withExtra("count", data.size());
  }

  private DocTemplate findVisible(Integer id) {
    return templateRepository
        .findById(id)
        .filter(t -> t.getOrganizationId() == null
            || Objects.equals(t.getOrganizationId(), currentUserService.organizationId()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found"));
  }

  private DocTemplate requireOwned(Integer id) {
    return templateRepository
        .findByIdAndOrganizationId(id, currentUserService.organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found"));
  }

  private DocTemplateResponseDto toDocTemplateResponse(DocTemplate template) {
    return new DocTemplateResponseDto(
        template.getId(),
        template.getTitle(),
        template.getDescription(),
        template.getImageUrl(),
        template.getType(),
        Boolean.TRUE.equals(template.getFavorite()),
        Boolean.TRUE.equals(template.getFavorite()),
        Boolean.TRUE.equals(template.getPremium()),
        template.getCategory(),
        template.getStatus(),
        template.getTags() == null ? List.of() : template.getTags(),
        template.getCreatedBy(),
        template.getDisplayName(),
        template.getSchemaData() == null ? Map.of() : template.getSchemaData(),
        template.getCreatedAt(),
        template.getUpdatedAt());
  }


  private Map<String, Object> jsonObject(com.fasterxml.jackson.databind.JsonNode value) {
    if (value == null || !value.isObject()) return Map.of();
    return objectMapper.convertValue(value, new com.fasterxml.jackson.core.type.TypeReference<>() {});
  }
}
