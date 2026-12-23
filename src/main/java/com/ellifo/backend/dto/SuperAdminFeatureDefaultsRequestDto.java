package com.ellifo.backend.dto;
import java.util.Map;
import jakarta.validation.constraints.NotNull;
public record SuperAdminFeatureDefaultsRequestDto(@NotNull Map<String, Object> defaults) {}
