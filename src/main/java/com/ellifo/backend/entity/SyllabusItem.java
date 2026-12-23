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
@Table(name = "syllabus_items")
public class SyllabusItem {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "syllabus_id", nullable = false)
  private Integer syllabusId;

  @Column(name = "parent_id")
  private Integer parentId;

  @Column(name = "item_type", nullable = false, length = 20)
  private String itemType;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "learning_objectives", columnDefinition = "TEXT")
  private String learningObjectives;

  @Column(name = "learning_outcomes", columnDefinition = "TEXT")
  private String learningOutcomes;

  @Column(name = "estimated_minutes")
  private Integer estimatedMinutes;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Column(nullable = false, length = 20)
  private String status = "ACTIVE";

  @Column(name = "origin_mapping_id")
  private Integer originMappingId;

  @Column(name = "source_item_id")
  private Integer sourceItemId;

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
  void setCreationTimestamps() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    if (updatedAt == null) updatedAt = now;
  }

  @PreUpdate
  void setUpdateTimestamp() {
    updatedAt = Instant.now();
  }
}
