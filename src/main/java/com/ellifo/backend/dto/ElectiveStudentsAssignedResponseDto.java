package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ElectiveStudentsAssignedResponseDto(@JsonProperty("assigned_count") int assignedCount) {}
