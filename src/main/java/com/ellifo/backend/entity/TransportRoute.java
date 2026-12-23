package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transport_routes")
public class TransportRoute {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(length = 30)
  private String code;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "vehicle_id")
  private Integer vehicleId;

  @Column(name = "driver_id")
  private Integer driverId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "path_geometry", columnDefinition = "json")
  private List<List<Double>> pathGeometry;

  @Column(name = "distance_m")
  private Integer distanceMeters;

  @Column(name = "duration_s")
  private Integer durationSeconds;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}
