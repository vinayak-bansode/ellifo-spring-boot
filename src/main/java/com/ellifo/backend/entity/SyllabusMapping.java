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
@Table(name = "syllabus_mappings")
public class SyllabusMapping {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "syllabus_id", nullable = false)
  private Integer syllabusId;

  @Column(name = "academic_year_id", nullable = false)
  private Integer academicYearId;

  @Column(name = "standard_id", nullable = false)
  private Integer standardId;

  @Column(name = "subject_id", nullable = false)
  private Integer subjectId;

  @Column(nullable = false, length = 20)
  private String status = "ACTIVE";

  @Column(name = "active_slot", columnDefinition = "TINYINT")
  private Integer activeSlot = 1;

  @Column(length = 500)
  private String notes;

  @Column(name = "carried_from_mapping_id")
  private Integer carriedFromMappingId;

  @Column(name = "retired_at")
  private Instant retiredAt;

  @Column(name = "retired_by")
  private Integer retiredBy;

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
