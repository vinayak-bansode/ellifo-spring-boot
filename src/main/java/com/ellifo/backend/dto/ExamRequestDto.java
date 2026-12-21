package com.ellifo.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public record ExamRequestDto(
    Integer academic_year_id,
    @NotNull Integer standard_id,
    @NotNull Integer subject_id,
    @NotBlank String title,
    String exam_code,
    @NotBlank String exam_type,
    String description,
    @NotNull @DecimalMin("0.01") @DecimalMax("999999") BigDecimal max_marks,
    @NotNull LocalDate start_date,
    @NotNull LocalDate end_date,
    LocalDate result_publish_date,
    String status) {
  public Map<String, Object> toMap() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("academic_year_id", academic_year_id);
    m.put("standard_id", standard_id);
    m.put("subject_id", subject_id);
    m.put("title", title);
    m.put("exam_code", exam_code);
    m.put("exam_type", exam_type);
    m.put("description", description);
    m.put("max_marks", max_marks);
    m.put("start_date", start_date);
    m.put("end_date", end_date);
    m.put("result_publish_date", result_publish_date);
    m.put("status", status);
    return m;
  }
}
