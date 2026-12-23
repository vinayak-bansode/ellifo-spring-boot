package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OnlineTestQuestionBankOptionDto(
    Integer id,
    @JsonProperty("option_text") String optionText,
    @JsonProperty("is_correct") boolean correct,
    @JsonProperty("order_index") Integer orderIndex) {}
