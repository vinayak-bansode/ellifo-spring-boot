package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record DocumentLockResponseDto(
    @JsonProperty("is_locked") Boolean locked,
    @JsonProperty("updated_count") int updatedCount) {}
