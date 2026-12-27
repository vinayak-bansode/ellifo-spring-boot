package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record AttendanceBulkMarkDto(
                @NotNull @JsonProperty("standard_id") Integer standardId,
                @JsonProperty("subject_id") Integer subjectId,
                @NotNull LocalDate attendanceDate,
                Integer slot,
                @NotEmpty List<@Valid AttendanceMarkItemDto> attendanceRecords) {

        public record AttendanceMarkItemDto(
                        @NotNull @JsonProperty("student_id") Integer studentId,
                        @NotNull @JsonProperty("is_present") Boolean present,
                        String reason) {
        }
}
