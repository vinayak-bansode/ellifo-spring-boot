package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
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
    name = "skill_results",
    uniqueConstraints =
        @UniqueConstraint(
            name = "unique_skill_result",
            columnNames = {"student_id", "skill_id", "academic_year_id", "term"}))
public class SkillResult {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "student_id", nullable = false)
  private Integer studentId;

  @Column(name = "skill_id", nullable = false)
  private Integer skillId;

  @Column(name = "academic_year_id", nullable = false)
  private Integer academicYearId;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(length = 100)
  private String term;

  @Column(name = "\"value\"", length = 255)
  private String value;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private Map<String, Object> data;

  @Column(columnDefinition = "TEXT")
  private String comment;

  @Column(name = "is_published", nullable = false)
  private boolean published;

  @Column(name = "recorded_by")
  private Integer recordedBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
