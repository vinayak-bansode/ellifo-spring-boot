package com.ellifo.backend.dto;

import com.ellifo.backend.constants.TeacherLeavePeriod;
import com.ellifo.backend.constants.TeacherLeaveStatus;
import com.ellifo.backend.constants.TeacherLeaveType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDate;

public record TeacherLeaveResponseDto(
    Integer id,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("teacher_id") Integer teacherId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("leave_type") TeacherLeaveType leaveType,
    @JsonProperty("start_date") LocalDate startDate,
    @JsonProperty("end_date") LocalDate endDate,
    @JsonProperty("half_day") boolean halfDay,
    @JsonProperty("half_day_period") TeacherLeavePeriod halfDayPeriod,
    String reason,
    TeacherLeaveStatus status,
    @JsonProperty("rejection_reason") String rejectionReason,
    @JsonProperty("action_by") Integer actionById,
    @JsonProperty("action_at") Instant actionAt,
    @JsonProperty("created_at") Instant createdAt,
    @JsonProperty("Teacher") UserSummary teacher,
    @JsonProperty("ActionBy") @JsonInclude(JsonInclude.Include.NON_NULL) UserSummary actionBy) {
  public record UserSummary(
      Integer id,
      @JsonProperty("first_name") String firstName,
      @JsonProperty("last_name") String lastName,
      String email,
      String phone) {}
}
