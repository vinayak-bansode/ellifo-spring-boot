package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "transport_route_stops",
    indexes = @Index(name = "idx_route_stop_sequence", columnList = "route_id, sequence"))
public class RouteStop {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "route_id", nullable = false)
  private Integer routeId;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(length = 255)
  private String landmark;

  @Column(nullable = false, precision = 10, scale = 7)
  private BigDecimal latitude;

  @Column(nullable = false, precision = 10, scale = 7)
  private BigDecimal longitude;

  @Column(nullable = false)
  private Integer sequence;

  @Column(name = "is_school", nullable = false)
  private boolean school;

  @Column(name = "pickup_time", length = 5)
  private String pickupTime;

  @Column(name = "drop_time", length = 5)
  private String dropTime;

  @Column(name = "radius_m", nullable = false)
  private Integer radiusMeters = 100;

  @Column(name = "leg_distance_m")
  private Integer legDistanceMeters;

  @Column(name = "leg_duration_s")
  private Integer legDurationSeconds;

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
