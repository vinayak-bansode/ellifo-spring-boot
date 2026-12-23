package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class StudentStandardQueryDto {
  @NotNull @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("academic_year_id") private Integer academicYearId;
}
