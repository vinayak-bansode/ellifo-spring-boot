package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.Valid;

@Data
public class OnlineTestRequestDto {
  @NotNull(groups = ValidationGroups.Create.class) @Positive(groups = ValidationGroups.Create.class)
  @JsonProperty("standard_id") private Integer standardId;
  @NotNull(groups = ValidationGroups.Create.class) @Positive(groups = ValidationGroups.Create.class)
  @JsonProperty("subject_id") private Integer subjectId;
  @NotBlank(groups = ValidationGroups.Create.class) private String title;
  private String instructions;
  @JsonProperty("duration_minutes") private Integer durationMinutes;
  @NotEmpty(groups = ValidationGroups.Create.class)
  private List<@Valid OnlineTestQuestionRequestDto> questions;
}
