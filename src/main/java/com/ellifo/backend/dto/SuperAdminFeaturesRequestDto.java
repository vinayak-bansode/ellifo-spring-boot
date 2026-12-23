package com.ellifo.backend.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import jakarta.validation.constraints.PositiveOrZero;
public record SuperAdminFeaturesRequestDto(Map<String, Boolean> overrides,
    @PositiveOrZero @JsonProperty("max_students") Integer maxStudents) {}
