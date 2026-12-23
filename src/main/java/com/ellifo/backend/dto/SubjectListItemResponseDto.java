package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SubjectListItemResponseDto(
    Integer id,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    String name,
    String code,
    String description,
    @JsonProperty("is_active") boolean active,
    @JsonProperty("is_elective") boolean elective) {}
