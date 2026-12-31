package com.ellifo.backend.dto;

import com.ellifo.backend.constants.TimetableDay;
import com.ellifo.backend.constants.TimetablePeriodType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.LocalTime;

/** Stable timetable response contract used by class, teacher, and student views. */
public record TimetableResponseDto(
    Integer id,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("subject_id") Integer subjectId,
    @JsonProperty("user_id") Integer userId,
    @JsonProperty("specific_date") LocalDate specificDate,
    @JsonProperty("day_of_week") TimetableDay dayOfWeek,
    @JsonProperty("start_time") LocalTime startTime,
    @JsonProperty("end_time") LocalTime endTime,
    @JsonProperty("period_name") String periodName,
    TimetablePeriodType type,
    @JsonProperty("room_info") String roomInfo,
    @JsonProperty("is_active") boolean active,
    @JsonProperty("override_of_id") Integer overrideOfId,
    @JsonProperty("override_date") LocalDate overrideDate,
    @JsonProperty("is_cancelled") boolean cancelled,
    @JsonProperty("Standard") StandardSummary standard,
    @JsonProperty("Subject") SubjectSummary subject,
    @JsonProperty("User") UserSummary user) {

  public record StandardSummary(Integer id, @JsonProperty("class_name") String className, String section, String stream) {}

  public record SubjectSummary(Integer id, String name) {}

  public record UserSummary(
      Integer id,
      @JsonProperty("first_name") String firstName,
      @JsonProperty("last_name") String lastName) {}
}
