package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StudentIdResponseDto(@JsonProperty("student_id") Integer studentId) {}
