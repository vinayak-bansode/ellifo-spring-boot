package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SuperAdminUsageDto(
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("student_count") long studentCount,
    @JsonProperty("teacher_count") long teacherCount,
    @JsonProperty("user_count") long userCount,
    @JsonProperty("max_students") Integer maxStudents) {}
