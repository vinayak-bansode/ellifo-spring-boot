package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Typed response contract used by the public online-test page. */
public record PublicOnlineTestResponseDto(
    Organization organization,
    Test test,
    List<Question> questions,
    @JsonProperty("already_attempted") boolean alreadyAttempted) {

  public record Organization(String name, @JsonProperty("logo_url") String logoUrl) {}

  public record Test(
      Integer id,
      String title,
      String instructions,
      @JsonProperty("duration_minutes") Integer durationMinutes,
      @JsonProperty("total_marks") Integer totalMarks) {}

  public record Question(
      Integer id,
      @JsonProperty("question_text") String questionText,
      Integer marks,
      @JsonProperty("order_index") Integer orderIndex,
      @JsonProperty("OnlineTestOptions") List<Option> options) {}

  public record Option(
      Integer id,
      @JsonProperty("option_text") String optionText,
      @JsonProperty("order_index") Integer orderIndex) {}
}
