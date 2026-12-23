package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class SubjectRequestDto {
  @NotBlank private String name;
  private String code;
  private String description;
  @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @JsonProperty("is_active") private Boolean active;
  @JsonProperty("is_elective") private Boolean elective;
}
