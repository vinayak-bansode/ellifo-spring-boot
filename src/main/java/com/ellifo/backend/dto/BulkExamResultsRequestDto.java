package com.ellifo.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BulkExamResultsRequestDto(
        @NotEmpty List<@Valid ExamResultRequestDto> results
) {
}
