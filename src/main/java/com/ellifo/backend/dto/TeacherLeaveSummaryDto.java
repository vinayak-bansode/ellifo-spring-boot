package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TeacherLeaveSummaryDto(
    int total,
    long pending,
    long approved,
    long rejected,
    long cancelled,
    @JsonProperty("totalApprovedDays") double totalApprovedDays) {}
