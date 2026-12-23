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
    name = "transport_trip_stops",
    uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "stop_id"}))
public class TripStop {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "trip_id", nullable = false)
  private Integer tripId;

  @Column(name = "stop_id", nullable = false)
  private Integer stopId;

  @Column(nullable = false)
  private Integer sequence;

  @Column(nullable = false, length = 20)
  private String status = "PENDING";

  @Column(name = "arrived_at")
  private Instant arrivedAt;

  @Column(name = "departed_at")
  private Instant departedAt;

  @Column(name = "approach_notified_at")
  private Instant approachNotifiedAt;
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
