package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.BindParam;
import java.time.LocalDate;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record AttendanceRangeFilterDto(
        @JsonProperty("standard_id") @BindParam("standard_id") Integer standardId,
        @JsonProperty("subject_id") @BindParam("subject_id") Integer subjectId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @JsonProperty("academic_year_id") @BindParam("academic_year_id") Integer academicYearId,
        Integer slot) {

    @AssertTrue(message = "startDate cannot be after endDate")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || !startDate.isAfter(endDate);
    }
}
