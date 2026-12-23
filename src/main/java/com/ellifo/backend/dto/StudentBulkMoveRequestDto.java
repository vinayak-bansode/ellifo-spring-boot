package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Data
public class StudentBulkMoveRequestDto {
  @NotEmpty @JsonProperty("student_ids") private List<@NotNull Integer> studentIds;
  @NotNull @JsonProperty("new_standard_id") private Integer newStandardId;
}
