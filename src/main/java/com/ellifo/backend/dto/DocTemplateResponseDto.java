package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Fixed API fields for a document template; schema_data remains template-defined JSON. */
public record DocTemplateResponseDto(
    Integer id,
    String title,
    String description,
    @JsonProperty("image_url") String imageUrl,
    String type,
    boolean favorite,
    @JsonProperty("is_favorite") boolean isFavorite,
    boolean premium,
    String category,
    String status,
    List<String> tags,
    String createdBy,
    @JsonProperty("display_name") String displayName,
    @JsonProperty("schema_data") Map<String, Object> schemaData,
    Instant createdAt,
    Instant updatedAt) {}
