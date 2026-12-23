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
    name = "transport_trip_locations",
    indexes = @Index(name = "idx_trip_location_time", columnList = "trip_id, recorded_at"))
public class TripLocation {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "trip_id", nullable = false)
  private Integer tripId;

  @Column(nullable = false, precision = 10, scale = 7)
  private java.math.BigDecimal latitude;

  @Column(nullable = false, precision = 10, scale = 7)
  private java.math.BigDecimal longitude;

  private Float speed;
  private Float heading;
  private Float accuracy;

  @Column(name = "recorded_at", nullable = false)
  private Instant recordedAt;
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  void onCreate() {
    if (createdAt == null) createdAt = Instant.now();
  }

}
