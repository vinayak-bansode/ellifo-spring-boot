package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Data
public class TimetableCopyWeekRequestDto {
  @NotNull @JsonProperty("from_date") private LocalDate fromDate;
  @NotNull @JsonProperty("to_date") private LocalDate toDate;
  @JsonProperty("standard_ids") private List<Integer> standardIds;
  @JsonProperty("teacher_ids") private List<Integer> teacherIds;

  @AssertTrue(message = "Choose a different week to copy into")
  public boolean isCopyDateDifferent() {
    return fromDate == null || toDate == null || !fromDate.equals(toDate);
  }
}
