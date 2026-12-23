package com.ellifo.backend.dto;

import com.ellifo.backend.constants.AdmissionStatus;
import jakarta.validation.constraints.NotNull;

public record AdmissionStatusRequestDto(@NotNull AdmissionStatus status) {}
