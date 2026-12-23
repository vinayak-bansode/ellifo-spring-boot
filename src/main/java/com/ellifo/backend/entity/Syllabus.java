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
@Table(name = "syllabi")
public class Syllabus {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(length = 100)
  private String board;

  @Column(name = "class_name", length = 50)
  private String className;

  @Column(name = "subject_name", length = 200)
  private String subjectName;

  @Column(length = 50)
  private String stream;

  @Column(length = 50)
  private String language;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "learning_objectives", columnDefinition = "TEXT")
  private String learningObjectives;

  @Column(nullable = false, length = 20)
  private String status = "ACTIVE";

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
