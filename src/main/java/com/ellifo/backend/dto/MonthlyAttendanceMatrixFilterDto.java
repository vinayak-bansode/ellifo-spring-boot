package com.ellifo.backend.dto;

import org.springframework.web.bind.annotation.BindParam;

public record MonthlyAttendanceMatrixFilterDto(
                @BindParam("standard_id") Integer standardId,
                Integer month,
                Integer year) {
}
