package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "transport_trip_students",
    uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "student_id"}))
public class TripStudent {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "trip_id", nullable = false)
  private Integer tripId;

  @Column(name = "student_id", nullable = false)
  private Integer studentId;

  @Column(name = "stop_id")
  private Integer stopId;

  @Column(nullable = false, length = 20)
  private String status = "PENDING";

  @Column(name = "boarded_at")
  private Instant boardedAt;

  @Column(name = "dropped_at")
  private Instant droppedAt;
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    if (updatedAt == null) updatedAt = now;
  }

  @PreUpdate
  void onUpdate() { updatedAt = Instant.now(); }

}
