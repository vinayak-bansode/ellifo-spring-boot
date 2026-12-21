package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record AttendanceDeleteFilterDto(
        @JsonProperty("standard_id") Integer standardId,
        LocalDate date) {
}
