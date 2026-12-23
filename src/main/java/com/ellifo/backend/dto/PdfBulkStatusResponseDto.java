package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record PdfBulkStatusResponseDto(
    String bulkRequestId,
    long total,
    long completed,
    long failed,
    String status,
    List<GeneratedDocumentResponseDto> documents) {}
