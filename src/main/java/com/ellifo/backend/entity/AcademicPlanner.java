package com.ellifo.backend.entity;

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
@Table(name = "academic_planners")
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

  @Column(nullable = false, columnDefinition = "ENUM('Event','Announcement','Holiday','Other')")
  private String type = "Other";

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

  @Column(columnDefinition = "ENUM('Low','Medium','High','Urgent')")
  private String priority = "Medium";

  @Column(columnDefinition = "ENUM('Draft','Published','Archived','Cancelled')")
  private String status = "Draft";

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
