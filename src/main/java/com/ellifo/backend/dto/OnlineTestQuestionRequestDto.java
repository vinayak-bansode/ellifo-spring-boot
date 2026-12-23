package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Data
public class OnlineTestQuestionRequestDto {
  @NotBlank @JsonProperty("question_text") private String questionText;
  @Positive private Integer marks;
  private String explanation;
  @NotEmpty @Size(min = 2) private List<@Valid OnlineTestOptionRequestDto> options;
}
