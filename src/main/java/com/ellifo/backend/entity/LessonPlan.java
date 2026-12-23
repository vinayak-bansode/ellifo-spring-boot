package com.ellifo.backend.entity;

import com.ellifo.backend.constants.LessonPlanStatus;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lesson_plans")
public class LessonPlan {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "academic_year_id", nullable = false)
  private Integer academicYearId;

  @Column(name = "standard_id", nullable = false)
  private Integer standardId;

  @Column(name = "section_id")
  private Integer sectionId;

  @Column(name = "subject_id")
  private Integer subjectId;

  @Column(name = "teacher_id", nullable = false)
  private Integer teacherId;

  @Column(name = "timetable_id")
  private Integer timetableId;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "learning_objectives", columnDefinition = "TEXT")
  private String learningObjectives;

  @Column(name = "learning_outcomes", columnDefinition = "TEXT")
  private String learningOutcomes;

  @Column(name = "planned_date", nullable = false)
  private LocalDate plannedDate;

  @Column(name = "start_time")
  private LocalTime startTime;

  @Column(name = "end_time")
  private LocalTime endTime;

  @Column(name = "planned_duration_minutes")
  private Integer plannedDurationMinutes;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanStatus status = LessonPlanStatus.DRAFT;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "published_by")
  private Integer publishedBy;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "completed_by")
  private Integer completedBy;

  @Column(name = "concurrency_stamp", nullable = false)
  private Integer concurrencyStamp = 0;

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
