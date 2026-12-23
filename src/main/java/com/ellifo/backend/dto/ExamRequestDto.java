package com.ellifo.backend.dto;

import com.ellifo.backend.constants.ExamStatus;
import com.ellifo.backend.constants.ExamType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ExamRequestDto(
    Integer academic_year_id,
    @NotNull Integer standard_id,
    @NotNull Integer subject_id,
    @NotBlank String title,
    String exam_code,
    @NotNull ExamType exam_type,
    String description,
    @NotNull @DecimalMin("0.01") @DecimalMax("999999") BigDecimal max_marks,
    @NotNull LocalDate start_date,
    @NotNull LocalDate end_date,
    LocalDate result_publish_date,
    ExamStatus status) {}
