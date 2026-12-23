package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OnlineTestStartRequestDto(@JsonProperty("first_name") String firstName,
    @JsonProperty("last_name") String lastName, String email, String phone) {}
