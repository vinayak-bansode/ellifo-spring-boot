package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FeatureCatalogItemDto(
    String key,
    String label,
    String description,
    @JsonProperty("enabled_by_default") boolean enabledByDefault) {}
