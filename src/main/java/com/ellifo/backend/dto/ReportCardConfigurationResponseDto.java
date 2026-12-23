package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;

public record ReportCardConfigurationResponseDto(
    Integer id,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("template_id") Integer templateId,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("config_data") Map<String, Object> configData,
    @JsonProperty("is_published") boolean published,
    @JsonProperty("created_by") Integer createdBy,
    @JsonProperty("updated_by") Integer updatedBy,
    @JsonProperty("created_at") Instant createdAt,
    @JsonProperty("updated_at") Instant updatedAt) {}
