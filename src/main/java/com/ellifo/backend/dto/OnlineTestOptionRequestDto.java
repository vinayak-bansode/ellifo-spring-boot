package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class OnlineTestOptionRequestDto {
  @NotBlank @JsonProperty("option_text") private String optionText;
  @JsonProperty("is_correct") private Boolean correct;
}
