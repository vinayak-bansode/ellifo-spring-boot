package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StudentMoveResponseDto(
    @JsonProperty("student_id") Integer studentId,
    @JsonProperty("student_name") String studentName,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("previous_standard") StandardSummaryDto previousStandard,
    @JsonProperty("new_standard") StandardSummaryDto newStandard,
    @JsonProperty("mapping_id") Integer mappingId) {}
