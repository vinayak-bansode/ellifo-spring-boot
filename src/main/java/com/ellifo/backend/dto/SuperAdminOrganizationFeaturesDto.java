package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record SuperAdminOrganizationFeaturesDto(
    @JsonProperty("organization_id") Integer organizationId,
    Map<String, Object> overrides,
    @JsonProperty("max_students") Integer maxStudents,
    @JsonProperty("student_count") long studentCount) {}
