package com.ellifo.backend.entity;

import jakarta.persistence.*;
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
@Table(name = "generated_documents")
public class GeneratedDocument {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "academic_year_id")
  private Integer academicYearId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "pdf_options", columnDefinition = "json")
  private Map<String, Object> pdfOptions;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "request_payload", columnDefinition = "json")
  private Map<String, Object> requestPayload;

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

  @Column(columnDefinition = "ENUM('PENDING','PROCESSING','COMPLETED','FAILED')")
  private String status = "COMPLETED";

  @Column(name = "error_message", columnDefinition = "TEXT")
  private String errorMessage;

  @Column(name = "generated_by")
  private Integer generatedBy;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "data_json", columnDefinition = "json")
  private Map<String, Object> dataJson;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private Map<String, Object> metadata;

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
