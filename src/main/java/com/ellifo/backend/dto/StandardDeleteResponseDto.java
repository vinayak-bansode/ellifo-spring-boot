package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StandardDeleteResponseDto(@JsonProperty("subjects_deleted") int subjectsDeleted) {}
