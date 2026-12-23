package com.ellifo.backend.dto;

import com.ellifo.backend.constants.TimetableDay;
import com.ellifo.backend.constants.TimetablePeriodType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Data;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Data
public class TimetableEntryRequestDto {
  private Integer id;
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @NotNull @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("subject_id") private Integer subjectId;
  @JsonProperty("user_id") private Integer userId;
  @JsonProperty("specific_date") private LocalDate specificDate;
  @JsonProperty("day_of_week") private TimetableDay dayOfWeek;
  @NotNull @JsonProperty("start_time") private LocalTime startTime;
  @NotNull @JsonProperty("end_time") private LocalTime endTime;
  @JsonProperty("period_name") private String periodName;
  private TimetablePeriodType type = TimetablePeriodType.LECTURE;
  @JsonProperty("room_info") private String roomInfo;
  @JsonProperty("is_active") private Boolean active;
  @JsonProperty("is_cancelled") private Boolean cancelled;
  @JsonProperty("override_of_id") private Integer overrideOfId;
  @JsonProperty("override_date") private LocalDate overrideDate;
  @JsonProperty("allow_conflict") private Boolean allowConflict;

  @AssertTrue(message = "end_time must be after start_time")
  public boolean isTimeRangeValid() {
    return startTime == null || endTime == null || endTime.isAfter(startTime);
  }

  @AssertTrue(message = "day_of_week is required for a weekly period")
  public boolean isWeeklyDayPresent() {
    return specificDate != null || dayOfWeek != null;
  }

  @AssertTrue(message = "override_date is required for a dated override")
  public boolean isOverrideDatePresent() {
    return overrideOfId == null || overrideDate != null || specificDate != null;
  }
}
