package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/** Standard record shape returned by class-management endpoints. */
public record StandardResponseDto(
    Integer id,
    @JsonProperty("class_name") String className,
    String section,
    String stream,
    @JsonProperty("room_name") String roomName,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("created_at") Instant createdAt,
    @JsonProperty("updated_at") Instant updatedAt) {}
