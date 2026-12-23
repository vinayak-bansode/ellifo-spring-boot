package com.ellifo.backend.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
public record NotificationPreferencesRequestDto(
    @JsonProperty("push_enabled") Boolean pushEnabled,
    Map<String, Boolean> categories) {}
