package com.ellifo.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ExamResultRequestDto(
        @NotNull Integer exam_id,
        @NotNull Integer student_id,
        @NotNull @DecimalMin("0") BigDecimal marks,
        @NotNull @DecimalMin("0.01") BigDecimal max_marks,
        Boolean is_absent,
        String comment
) {
}
