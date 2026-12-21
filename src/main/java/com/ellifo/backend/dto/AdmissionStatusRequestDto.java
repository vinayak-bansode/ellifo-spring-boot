package com.ellifo.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record AdmissionStatusRequestDto(@NotBlank String status) {}
