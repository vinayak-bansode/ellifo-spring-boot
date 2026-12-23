package com.ellifo.backend.entity;

import com.ellifo.backend.constants.GeneratedDocumentStatus;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "generated_documents",
    indexes = {
      @Index(name = "idx_generated_document_org_created", columnList = "organization_id, created_at"),
      @Index(name = "idx_generated_document_org_bulk", columnList = "organization_id, bulk_request_id")
    })
public class GeneratedDocument {
  private static final ObjectMapper JSON_MAPPER = new ObjectMapper().findAndRegisterModules();
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "academic_year_id")
  private Integer academicYearId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "pdf_options", columnDefinition = "json")
  private JsonNode pdfOptions;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "request_payload", columnDefinition = "json")
  private JsonNode requestPayload;

  @Column(name = "template_id")
  private Integer templateId;

  @Column(name = "template_type", nullable = false, length = 50)
  private String templateType;

  @Column(nullable = false, length = 255)
  private String filename;

  @Column(name = "file_path", length = 500)
  private String filePath;

  @Column(name = "public_url", length = 500)
  private String publicUrl;

  @Column(name = "file_size")
  private String fileSize;

  @Column
  @Enumerated(EnumType.STRING)
  private GeneratedDocumentStatus status = GeneratedDocumentStatus.COMPLETED;

  @Column(name = "error_message", columnDefinition = "TEXT")
  private String errorMessage;

  @Column(name = "generated_by")
  private Integer generatedBy;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "data_json", columnDefinition = "json")
  private JsonNode dataJson;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private JsonNode metadata;

  public void setRequestPayload(Object value) {
    this.requestPayload = toJsonNode(value);
  }

  public void setDataJson(Object value) {
    this.dataJson = toJsonNode(value);
  }

  private JsonNode toJsonNode(Object value) {
    if (value == null) return null;
    if (value instanceof JsonNode node) return node;
    return JSON_MAPPER.valueToTree(value);
  }

  @Column(name = "is_bulk")
  private Boolean bulk = false;

  @Column(name = "is_locked")
  private Boolean locked = true;

  @Column(name = "is_published", nullable = false)
  private Boolean published = false;

  @Column(name = "bulk_count")
  private Integer bulkCount;

  @Column(name = "bulk_request_id")
  private String bulkRequestId;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @Column(name = "reference_id")
  private Integer referenceId;
}
