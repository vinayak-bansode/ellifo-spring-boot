package com.ellifo.backend.dto;

import com.ellifo.backend.constants.TeacherLeavePeriod;
import com.ellifo.backend.constants.TeacherLeaveStatus;
import com.ellifo.backend.constants.TeacherLeaveType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class TeacherLeaveRequestDto {
  @JsonProperty("teacher_id") private Integer teacherId;
  @NotNull @JsonProperty("start_date") private LocalDate startDate;
  @NotNull @JsonProperty("end_date") private LocalDate endDate;
  @JsonProperty("leave_type") private TeacherLeaveType leaveType = TeacherLeaveType.CASUAL;
  @JsonProperty("half_day") private Boolean halfDay;
  @JsonProperty("half_day_period") private TeacherLeavePeriod halfDayPeriod;
  @JsonProperty("academic_year_id") private Integer academicYearId;
  private String reason;
  private TeacherLeaveStatus status;
  @JsonProperty("rejection_reason") private String rejectionReason;

  @jakarta.validation.constraints.AssertTrue(message = "Start date cannot be after end date")
  public boolean isDateRangeValid() {
    return startDate == null || endDate == null || !startDate.isAfter(endDate);
  }
}
