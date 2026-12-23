package com.ellifo.backend.dto;

public record PdfGenerationStatisticsResponseDto(long total, long completed, long pending, long failed) {}
