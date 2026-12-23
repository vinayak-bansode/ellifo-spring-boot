package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record OnlineTestSubmissionRequestDto(List<Answer> answers) {
  public record Answer(Integer id, @JsonProperty("question_id") Integer questionId,
      @JsonProperty("selected_option_id") Integer selectedOptionId,
      @JsonProperty("selectedOptionId") Integer selectedOptionIdCamel,
      @JsonProperty("option_id") Integer optionId) {}
}
