package com.ellifo.backend.dto;

import org.springframework.web.bind.annotation.BindParam;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MonthlyAttendanceMatrixFilterDto(
        @NotNull @BindParam("standard_id") Integer standardId,
        @NotNull @Min(1) @Max(12) Integer month,
        @NotNull @Min(1) Integer year) {
}
