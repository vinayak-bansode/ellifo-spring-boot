package com.ellifo.backend.entity;

import jakarta.persistence.Column;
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
    name = "online_test_answers",
    uniqueConstraints = @UniqueConstraint(columnNames = {"attempt_id", "question_id"}))
public class OnlineTestAnswer {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "attempt_id", nullable = false)
  private Integer attemptId;

  @Column(name = "question_id", nullable = false)
  private Integer questionId;

  @Column(name = "selected_option_id")
  private Integer selectedOptionId;

  @Column(name = "is_correct", nullable = false)
  private boolean correct;

  @Column(name = "marks_awarded", nullable = false, precision = 5, scale = 2)
  private BigDecimal marksAwarded = BigDecimal.ZERO;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
