package com.ellifo.backend.entity;

import com.ellifo.backend.constants.HomeworkStatus;

import com.ellifo.backend.constants.HomeworkSubmissionType;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "homeworks")
public class Homework {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "academic_year_id", nullable = false)
  private Integer academicYearId;

  @Column(name = "standard_id", nullable = false)
  private Integer standardId;

  @Column(name = "subject_id", nullable = false)
  private Integer subjectId;

  @Column(name = "teacher_id", nullable = false)
  private Integer teacherId;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "due_date", nullable = false)
  private LocalDateTime dueDate;

  @Column(name = "total_marks", nullable = false)
  private Integer totalMarks = 100;

  @Column(
      name = "submission_type",
      nullable = false)
  @Enumerated(EnumType.STRING)
  private HomeworkSubmissionType submissionType = HomeworkSubmissionType.HARD_SUBMISSION;

  @Column(name = "drive_folder_id")
  private String driveFolderId;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private HomeworkStatus status = HomeworkStatus.PUBLISHED;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  void create() {
    createdAt = updatedAt = Instant.now();
  }

  @PreUpdate
  void update() {
    updatedAt = Instant.now();
  }
}
