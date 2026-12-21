package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transport_trips")
public class TransportTrip {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;
    @Column(name = "route_id", nullable = false)
    private Integer routeId;
    @Column(name = "vehicle_id")
    private Integer vehicleId;
    @Column(name = "driver_id")
    private Integer driverId;
    @Column(name = "trip_type", nullable = false, length = 10)
    private String tripType = "PICKUP";
    @Column(name = "trip_date", nullable = false)
    private LocalDate tripDate;
    @Column(nullable = false, length = 20)
    private String status = "IN_PROGRESS";
    @Column(name = "started_at")
    private Instant startedAt;
    @Column(name = "ended_at")
    private Instant endedAt;
    @Column(name = "started_by")
    private Integer startedBy;
    @Column(name = "current_latitude", precision = 10, scale = 7)
    private BigDecimal currentLatitude;
    @Column(name = "current_longitude", precision = 10, scale = 7)
    private BigDecimal currentLongitude;
    @Column(name = "current_speed")
    private Float currentSpeed;
    @Column(name = "current_heading")
    private Float currentHeading;
    @Column(name = "last_location_at")
    private Instant lastLocationAt;
    @Column(name = "distance_travelled_m", nullable = false)
    private Integer distanceTravelledMeters = 0;
    @Column(columnDefinition = "TEXT")
    private String notes;
}
