package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ElectiveStudentResponseDto(
    Integer id,
    @JsonProperty("first_name") String firstName,
    @JsonProperty("last_name") String lastName,
    @JsonProperty("roll_number") String rollNumber,
    boolean enrolled) {}
