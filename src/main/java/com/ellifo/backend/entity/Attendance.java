package com.ellifo.backend.entity;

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
@Table(
    name = "attendance",
    indexes = {
      @Index(name = "idx_attendance_org_std_date", columnList = "organization_id, standard_id, attendance_date"),
      @Index(name = "idx_attendance_org_student_date", columnList = "organization_id, student_id, attendance_date")
    })
public class Attendance {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_id", nullable = false)
  private Student student;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @Column(name = "attendance_date", nullable = false)
  private LocalDate attendanceDate;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "standard_id", nullable = false)
  private Standard standard;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "academic_year_id")
  private AcademicYear academicYear;

  @Column(name = "is_present", nullable = false)
  private boolean present;

  @Column(columnDefinition = "TEXT")
  private String reason;

  @Column(name = "marked_by", length = 100)
  private String markedBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
