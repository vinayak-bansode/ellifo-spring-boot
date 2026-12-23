package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class SubjectCopyRequestDto {
  @NotNull @JsonProperty("from_standard_id") private Integer fromStandardId;
  @NotNull @JsonProperty("to_standard_id") private Integer toStandardId;
}
