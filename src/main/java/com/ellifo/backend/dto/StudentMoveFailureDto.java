package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StudentMoveFailureDto(
    @JsonProperty("student_id") Integer studentId, String reason) {}
