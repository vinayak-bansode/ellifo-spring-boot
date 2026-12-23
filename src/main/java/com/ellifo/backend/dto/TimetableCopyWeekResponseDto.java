package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;

/** Result payload for copying dated timetable periods. */
public record TimetableCopyWeekResponseDto(
    List<TimetableResponseDto> created,
    List<SkippedPeriod> skipped,
    @JsonProperty("source_count") int sourceCount) {

  public record SkippedPeriod(
      @JsonProperty("source_id") Integer sourceId,
      @JsonProperty("specific_date") LocalDate specificDate,
      String message) {}
}
