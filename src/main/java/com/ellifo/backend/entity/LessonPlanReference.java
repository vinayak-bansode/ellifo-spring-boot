package com.ellifo.backend.entity;

import com.ellifo.backend.constants.LessonPlanVisibility;

import com.ellifo.backend.constants.LessonPlanReferenceType;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lesson_plan_references")
public class LessonPlanReference {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "lesson_plan_id", nullable = false)
  private Integer lessonPlanId;

  @Column(name = "lesson_plan_item_id")
  private Integer lessonPlanItemId;

  @Column(
      name = "reference_type",
      nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanReferenceType referenceType = LessonPlanReferenceType.OTHER;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(length = 2048)
  private String url;

  @Column(name = "book_title", length = 255)
  private String bookTitle;

  @Column(length = 255)
  private String author;

  @Column(length = 100)
  private String edition;

  @Column(name = "chapter_or_page_range", length = 255)
  private String chapterOrPageRange;

  @Column(name = "syllabus_mapping_id")
  private Integer syllabusMappingId;

  @Column(name = "syllabus_item_id")
  private Integer syllabusItemId;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanVisibility visibility = LessonPlanVisibility.EVERYONE;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "updated_by")
  private Integer updatedBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    if (updatedAt == null) updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}
