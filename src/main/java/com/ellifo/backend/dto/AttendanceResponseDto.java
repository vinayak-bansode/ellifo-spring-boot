package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.Instant;

public record AttendanceResponseDto(
    Integer id,
    @JsonProperty("student_id") Integer studentId,
    @JsonProperty("student_name") String studentName,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("attendance_date") LocalDate attendanceDate,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("is_present") boolean present,
    String reason,
    @JsonProperty("marked_by") String markedBy,
    @JsonProperty("subject_id") @JsonInclude(JsonInclude.Include.NON_NULL) Integer subjectId,
    @JsonInclude(JsonInclude.Include.NON_NULL) Integer slot,
    @JsonProperty("marked_by_name") @JsonInclude(JsonInclude.Include.NON_NULL) String markedByName,
    @JsonProperty("created_at") @JsonInclude(JsonInclude.Include.NON_NULL) Instant createdAt) {}
