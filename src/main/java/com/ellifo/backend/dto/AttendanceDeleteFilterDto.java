package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;

public record AttendanceDeleteFilterDto(
    @NotNull @JsonProperty("standard_id") Integer standardId,
    @NotNull LocalDate date) {}
