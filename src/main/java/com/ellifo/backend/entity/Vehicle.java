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
    name = "transport_vehicles",
    uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "vehicle_number"}))
public class Vehicle {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "vehicle_number", nullable = false, length = 30)
  private String vehicleNumber;

  @Column(length = 100)
  private String name;

  @Column(name = "vehicle_type", nullable = false, length = 20)
  private String vehicleType = "BUS";

  private Integer capacity;

  @Column(length = 100)
  private String model;

  @Column(name = "driver_id")
  private Integer driverId;

  @Column(name = "helper_name", length = 100)
  private String helperName;

  @Column(name = "helper_phone", length = 20)
  private String helperPhone;

  @Column(name = "insurance_expiry")
  private LocalDate insuranceExpiry;

  @Column(name = "fitness_expiry")
  private LocalDate fitnessExpiry;

  @Column(columnDefinition = "TEXT")
  private String notes;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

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
