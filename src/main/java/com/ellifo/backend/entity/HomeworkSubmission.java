package com.ellifo.backend.entity;

import com.ellifo.backend.constants.HomeworkSubmissionStatus;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "homework_submissions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"homework_id", "student_id"}))
public class HomeworkSubmission {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "homework_id", nullable = false)
  private Integer homeworkId;

  @Column(name = "student_id", nullable = false)
  private Integer studentId;

  @Column(name = "submission_date", nullable = false)
  private Instant submissionDate;

  @Column(name = "drive_folder_id")
  private String driveFolderId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "file_details", columnDefinition = "json")
  private List<Map<String, Object>> fileDetails;

  @Column(name = "marks_obtained", precision = 5, scale = 2)
  private BigDecimal marksObtained;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private HomeworkSubmissionStatus status = HomeworkSubmissionStatus.SUBMITTED;

  @Column(columnDefinition = "TEXT")
  private String feedback;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  void create() {
    if (submissionDate == null) submissionDate = Instant.now();
    createdAt = updatedAt = Instant.now();
  }

  @PreUpdate
  void update() {
    updatedAt = Instant.now();
  }
}
