package com.ellifo.backend.dto;

import com.ellifo.backend.constants.GeneratedDocumentStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record GeneratedDocumentResponseDto(
    Integer id,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("pdf_options") Object pdfOptions,
    @JsonProperty("request_payload") Object requestPayload,
    @JsonProperty("template_id") Integer templateId,
    @JsonProperty("template_type") String templateType,
    String filename,
    @JsonProperty("file_path") String filePath,
    @JsonProperty("public_url") String publicUrl,
    @JsonProperty("file_size") String fileSize,
    GeneratedDocumentStatus status,
    @JsonProperty("error_message") String errorMessage,
    @JsonProperty("generated_by") Integer generatedBy,
    @JsonProperty("data_json") Object dataJson,
    Object metadata,
    @JsonProperty("is_bulk") Boolean bulk,
    @JsonProperty("is_locked") Boolean locked,
    @JsonProperty("is_published") Boolean published,
    @JsonProperty("bulk_count") Integer bulkCount,
    @JsonProperty("bulk_request_id") String bulkRequestId,
    @JsonProperty("created_at") Instant createdAt,
    @JsonProperty("updated_at") Instant updatedAt,
    @JsonProperty("reference_id") Integer referenceId) {}
