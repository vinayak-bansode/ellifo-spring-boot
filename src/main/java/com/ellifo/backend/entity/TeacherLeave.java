package com.ellifo.backend.entity;

import com.ellifo.backend.constants.TeacherLeavePeriod;
import com.ellifo.backend.constants.TeacherLeaveStatus;
import com.ellifo.backend.constants.TeacherLeaveType;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "teacher_leaves")
public class TeacherLeave {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "teacher_id", nullable = false)
  private User teacher;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "academic_year_id")
  private AcademicYear academicYear;

  @Column(name = "leave_type", nullable = false, length = 50)
  @Enumerated(EnumType.STRING)
  private TeacherLeaveType leaveType = TeacherLeaveType.CASUAL;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  @Column(name = "half_day", nullable = false)
  private boolean halfDay;

  @Column(name = "half_day_period", length = 20)
  @Enumerated(EnumType.STRING)
  private TeacherLeavePeriod halfDayPeriod;

  @Column(columnDefinition = "TEXT")
  private String reason;

  @Column(nullable = false, length = 20)
  @Enumerated(EnumType.STRING)
  private TeacherLeaveStatus status = TeacherLeaveStatus.PENDING;

  @Column(name = "rejection_reason", columnDefinition = "TEXT")
  private String rejectionReason;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "action_by")
  private User actionBy;

  @Column(name = "action_at")
  private Instant actionAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}
