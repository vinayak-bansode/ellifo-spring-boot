package com.ellifo.backend.entity;

import com.ellifo.backend.constants.OnlineTestAttemptStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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
    name = "online_test_attempts",
    uniqueConstraints = @UniqueConstraint(columnNames = {"test_id", "student_id"}),
    indexes = @Index(name = "idx_online_test_guest_email", columnList = "test_id, guest_email"))
public class OnlineTestAttempt {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "test_id", nullable = false)
  private Integer testId;

  @Column(name = "student_id")
  private Integer studentId;

  @Column(name = "guest_first_name", length = 100)
  private String guestFirstName;

  @Column(name = "guest_last_name", length = 100)
  private String guestLastName;

  @Column(name = "guest_email", length = 150)
  private String guestEmail;

  @Column(name = "guest_phone", length = 20)
  private String guestPhone;

  @Column(name = "started_at", nullable = false)
  private Instant startedAt;

  @Column(name = "submitted_at")
  private Instant submittedAt;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private OnlineTestAttemptStatus status = OnlineTestAttemptStatus.IN_PROGRESS;

  @Column(name = "total_marks")
  private Integer totalMarks;

  @Column(name = "marks_obtained", precision = 5, scale = 2)
  private BigDecimal marksObtained;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
