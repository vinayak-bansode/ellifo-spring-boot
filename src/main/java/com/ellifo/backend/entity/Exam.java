package com.ellifo.backend.entity;

import com.ellifo.backend.constants.ExamResultStatus;

import com.ellifo.backend.constants.ExamStatus;

import com.ellifo.backend.constants.ExamType;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exams")
public class Exam {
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

  @Column(nullable = false, length = 255)
  private String title;

  @Column(name = "exam_code", length = 50)
  private String examCode;

  @Column(
      name = "exam_type",
      nullable = false)
  @Enumerated(EnumType.STRING)
  private ExamType examType;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "max_marks", nullable = false, precision = 8, scale = 2)
  private BigDecimal maxMarks;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  @Column(name = "result_publish_date")
  private LocalDate resultPublishDate;

  @Column
  @Enumerated(EnumType.STRING)
  private ExamStatus status;

  @Column(name = "result_status")
  @Enumerated(EnumType.STRING)
  private ExamResultStatus resultStatus;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
