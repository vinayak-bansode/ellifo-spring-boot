package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record BulkStudentMoveResponseDto(
    List<StudentMoveResponseDto> moved,
    List<StudentMoveFailureDto> failed,
    @JsonProperty("moved_count") int movedCount,
    @JsonProperty("failed_count") int failedCount) {}
