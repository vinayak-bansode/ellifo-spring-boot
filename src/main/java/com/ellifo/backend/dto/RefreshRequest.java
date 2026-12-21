package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(
    @NotBlank @JsonProperty("refreshToken") @JsonAlias({"token", "refresh_token"})
        String refreshToken) {}
