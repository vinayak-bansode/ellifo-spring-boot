package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StandardSummaryDto(
    Integer id,
    @JsonProperty("class_name") String className,
    String section,
    String stream) {}
