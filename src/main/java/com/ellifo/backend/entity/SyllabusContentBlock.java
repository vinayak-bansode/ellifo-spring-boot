package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "syllabus_content_blocks")
public class SyllabusContentBlock {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "syllabus_id", nullable = false)
  private Integer syllabusId;

  @Column(name = "item_id", nullable = false)
  private Integer itemId;

  @Column(name = "block_type", nullable = false, length = 20)
  private String blockType;

  @Column(nullable = false, length = 40)
  private String purpose = "NOTES";

  @Column(length = 255)
  private String title;

  @Column(name = "body_html", columnDefinition = "MEDIUMTEXT")
  private String bodyHtml;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(length = 2048)
  private String url;

  @Column(name = "video_id", length = 20)
  private String videoId;

  @Column(name = "file_key", length = 512)
  private String fileKey;

  @Column(name = "file_name", length = 255)
  private String fileName;

  @Column(name = "file_type", length = 100)
  private String fileType;

  @Column(name = "file_size")
  private Integer fileSize;

  @Column(name = "estimated_minutes")
  private Integer estimatedMinutes;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Column(nullable = false, length = 20)
  private String status = "ACTIVE";

  @Column(name = "origin_mapping_id")
  private Integer originMappingId;

  @Column(name = "source_block_id")
  private Integer sourceBlockId;

  @Column(name = "superseded_by_id")
  private Integer supersededById;

  @Column(name = "concurrency_stamp", nullable = false)
  private Integer concurrencyStamp = 0;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "updated_by")
  private Integer updatedBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}
