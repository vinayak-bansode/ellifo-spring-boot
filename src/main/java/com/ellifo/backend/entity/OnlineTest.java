package com.ellifo.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "online_tests")
public class OnlineTest {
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
  private String instructions;

  @Column(name = "duration_minutes", nullable = false)
  private Integer durationMinutes = 30;

  @Column(name = "total_marks", nullable = false)
  private Integer totalMarks = 0;

  @Column(nullable = false, columnDefinition = "ENUM('DRAFT','ACTIVE','CLOSED')")
  private String status = "DRAFT";

  @Column(name = "public_token", nullable = false, unique = true, length = 64)
  private String publicToken;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
