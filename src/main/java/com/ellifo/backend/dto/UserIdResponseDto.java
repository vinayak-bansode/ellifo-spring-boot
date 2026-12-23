package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UserIdResponseDto(@JsonProperty("user_id") Integer userId) {}
