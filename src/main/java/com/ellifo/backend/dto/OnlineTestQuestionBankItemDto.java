package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record OnlineTestQuestionBankItemDto(
    Integer id,
    @JsonProperty("question_text") String questionText,
    Integer marks,
    String explanation,
    List<OnlineTestQuestionBankOptionDto> options,
    @JsonProperty("test_id") Integer testId,
    @JsonProperty("test_title") String testTitle,
    @JsonProperty("standard_id") Integer standardId) {}
