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
@Table(
    name = "syllabus_mapping_overrides",
    uniqueConstraints =
        @UniqueConstraint(
            name = "unique_syllabus_override",
            columnNames = {"mapping_id", "entity_type", "source_id"}))
public class SyllabusMappingOverride {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "mapping_id", nullable = false)
  private Integer mappingId;

  @Column(name = "entity_type", nullable = false, length = 10)
  private String entityType;

  @Column(name = "source_id", nullable = false)
  private Integer sourceId;

  @Column(name = "replacement_id")
  private Integer replacementId;

  @Column(nullable = false, length = 20)
  private String reason;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "updated_by")
  private Integer updatedBy;
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    if (updatedAt == null) updatedAt = now;
  }

  @PreUpdate
  void onUpdate() { updatedAt = Instant.now(); }

}
