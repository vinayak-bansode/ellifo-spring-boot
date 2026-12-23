package com.ellifo.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginCodeRequestDto(@NotBlank String code) {}
