package com.ellifo.backend.entity;

import com.ellifo.backend.constants.LessonPlanCoverageStatus;

import com.ellifo.backend.constants.LessonPlanSourceType;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lesson_plan_items")
public class LessonPlanItem {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "lesson_plan_id", nullable = false)
  private Integer lessonPlanId;

  @Column(name = "source_type", nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanSourceType sourceType = LessonPlanSourceType.CUSTOM;

  @Column(name = "syllabus_mapping_id")
  private Integer syllabusMappingId;

  @Column(name = "syllabus_item_id")
  private Integer syllabusItemId;

  @Column(name = "parent_id")
  private Integer parentId;

  @Column(name = "item_type", nullable = false, length = 30)
  private String itemType = "TOPIC";

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "body_html", columnDefinition = "TEXT")
  private String bodyHtml;

  @Column(name = "learning_objectives", columnDefinition = "TEXT")
  private String learningObjectives;

  @Column(name = "learning_outcomes", columnDefinition = "TEXT")
  private String learningOutcomes;

  @Column(name = "planned_minutes")
  private Integer plannedMinutes;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Column(name = "teacher_notes", columnDefinition = "TEXT")
  private String teacherNotes;

  @Column(
      name = "coverage_status",
      nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanCoverageStatus coverageStatus = LessonPlanCoverageStatus.NOT_STARTED;

  @Column(name = "covered_minutes")
  private Integer coveredMinutes;

  @Column(name = "covered_at")
  private Instant coveredAt;

  @Column(name = "coverage_notes", columnDefinition = "TEXT")
  private String coverageNotes;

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
