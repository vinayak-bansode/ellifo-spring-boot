package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record DeleteCountResponseDto(@JsonProperty("deleted_count") int deletedCount) {}
