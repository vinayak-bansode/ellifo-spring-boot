package com.ellifo.backend.entity;

import com.ellifo.backend.constants.ExamResultGrade;

import jakarta.persistence.Column;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "exam_results",
    uniqueConstraints =
        @UniqueConstraint(
            name = "unique_exam_student",
            columnNames = {"exam_id", "student_id"}))
public class ExamResult {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "exam_id", nullable = false)
  private Integer examId;

  @Column(name = "student_id", nullable = false)
  private Integer studentId;

  @Column(nullable = false, precision = 8, scale = 2)
  private BigDecimal marks;

  @Column(name = "max_marks", nullable = false, precision = 8, scale = 2)
  private BigDecimal maxMarks;

  @Column(precision = 5, scale = 2)
  private BigDecimal percentage;

  @Column(precision = 5, scale = 2)
  private BigDecimal percentile;

  @Column
  @Enumerated(EnumType.STRING)
  private ExamResultGrade grade;

  @Column(name = "is_absent", nullable = false)
  private boolean absent;

  @Column(columnDefinition = "TEXT")
  private String comment;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "updated_by")
  private Integer updatedBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
