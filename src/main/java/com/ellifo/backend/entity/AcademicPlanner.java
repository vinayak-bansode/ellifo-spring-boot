package com.ellifo.backend.entity;

import com.ellifo.backend.constants.AcademicPlannerPriority;
import com.ellifo.backend.constants.AcademicPlannerStatus;
import com.ellifo.backend.constants.AcademicPlannerType;

import jakarta.persistence.*;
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
    name = "academic_planners",
    indexes = {
      @Index(name = "idx_planner_org_start", columnList = "organization_id, start_date"),
      @Index(name = "idx_planner_org_year_status", columnList = "organization_id, academic_year_id, status")
    })
public class AcademicPlanner {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "academic_year_id")
  private AcademicYear academicYear;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "created_by")
  private User creator;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private AcademicPlannerType type = AcademicPlannerType.Other;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String body;

  @Column(name = "start_date")
  private Instant startDate;

  @Column(name = "end_date")
  private Instant endDate;

  @Column(length = 255)
  private String location;

  @Column
  @Enumerated(EnumType.STRING)
  private AcademicPlannerPriority priority = AcademicPlannerPriority.Medium;

  @Column
  @Enumerated(EnumType.STRING)
  private AcademicPlannerStatus status = AcademicPlannerStatus.Draft;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private List<Map<String, Object>> attachments;

  @Column(name = "is_recurring", nullable = false)
  private boolean recurring;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "recurrence_rule", columnDefinition = "json")
  private Map<String, Object> recurrenceRule;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "target_audience", columnDefinition = "json")
  private List<Integer> targetAudience;

  @Column(name = "color_code", length = 7)
  private String colorCode;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
