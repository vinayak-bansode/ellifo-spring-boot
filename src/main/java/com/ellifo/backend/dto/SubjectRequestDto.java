package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class SubjectRequestDto {
  @NotBlank private String name;
  private String code;
  private String description;
  @JsonAlias("standardId") @JsonProperty("standard_id") private Integer standardId;
  @JsonAlias("academicYearId") @JsonProperty("academic_year_id") private Integer academicYearId;
  @JsonAlias({"active", "isActive"}) @JsonProperty("is_active") private Boolean active;
  @JsonAlias({"elective", "isElective"}) @JsonProperty("is_elective") private Boolean elective;
}
