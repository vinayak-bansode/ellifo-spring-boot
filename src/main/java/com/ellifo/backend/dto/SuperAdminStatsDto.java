package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SuperAdminStatsDto(
    @JsonProperty("total_organizations") int totalOrganizations,
    @JsonProperty("active_organizations") long activeOrganizations,
    @JsonProperty("inactive_organizations") long inactiveOrganizations,
    @JsonProperty("total_students") long totalStudents,
    @JsonProperty("total_teachers") long totalTeachers) {}
