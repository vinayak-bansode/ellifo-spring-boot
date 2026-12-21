package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.util.List;

public record AttendanceBulkMarkDto(
                @JsonProperty("standard_id") Integer standardId,
                @JsonProperty("subject_id") Integer subjectId,
                LocalDate attendanceDate,
                List<AttendanceMarkItemDto> attendanceRecords) {

        public record AttendanceMarkItemDto(
                        @JsonProperty("student_id") Integer studentId,
                        @JsonProperty("is_present") Boolean present,
                        String reason) {
        }
}
