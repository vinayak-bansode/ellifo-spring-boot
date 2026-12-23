package com.ellifo.backend.entity;

import com.ellifo.backend.constants.TimetablePeriodType;

import com.ellifo.backend.constants.TimetableDay;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "timetables")
public class Timetable {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "academic_year_id", nullable = false)
  private AcademicYear academicYear;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "standard_id", nullable = false)
  private Standard standard;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "subject_id")
  private Subject subject;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id")
  private User user;

  @Column(name = "specific_date")
  private LocalDate specificDate;

  @Column(
      name = "day_of_week",
      nullable = false)
  @Enumerated(EnumType.STRING)
  private TimetableDay dayOfWeek;

  @Column(name = "start_time", nullable = false)
  private LocalTime startTime;

  @Column(name = "end_time", nullable = false)
  private LocalTime endTime;

  @Column(name = "period_name", length = 100)
  private String periodName;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private TimetablePeriodType type = TimetablePeriodType.LECTURE;

  @Column(name = "room_info", length = 255)
  private String roomInfo;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "override_of_id")
  private Timetable overrideOf;

  @Column(name = "override_date")
  private LocalDate overrideDate;

  @Column(name = "is_cancelled", nullable = false)
  private boolean cancelled;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
