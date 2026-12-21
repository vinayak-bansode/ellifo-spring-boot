package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.BindParam;

public record AttendanceRangeFilterDto(
                @JsonProperty("standard_id") @BindParam("standard_id") String standardId,
                @JsonProperty("subject_id") @BindParam("subject_id") String subjectId,
                String startDate,
                String endDate,
                @JsonProperty("academic_year_id") @BindParam("academic_year_id") String academicYearId,
                String slot) {
}
