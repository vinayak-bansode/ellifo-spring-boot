package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AdmissionIdResponseDto(@JsonProperty("admission_id") Integer admissionId) {}
