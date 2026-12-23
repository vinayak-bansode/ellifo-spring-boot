package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SubjectCopyResponseDto(
    @JsonProperty("created_count") int createdCount,
    @JsonProperty("skipped_count") int skippedCount) {}
