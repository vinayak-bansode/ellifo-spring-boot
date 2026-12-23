package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Data
public class TimetableBulkRequestDto {
  @NotNull @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @NotEmpty private List<@Valid TimetableEntryRequestDto> entries;
  @JsonProperty("continue_on_error") private Boolean continueOnError;
}
