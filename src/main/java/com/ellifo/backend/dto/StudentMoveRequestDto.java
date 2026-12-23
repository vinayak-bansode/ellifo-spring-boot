package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class StudentMoveRequestDto {
  @NotNull @JsonProperty("student_id") private Integer studentId;
  @NotNull @JsonProperty("new_standard_id") private Integer newStandardId;
}
