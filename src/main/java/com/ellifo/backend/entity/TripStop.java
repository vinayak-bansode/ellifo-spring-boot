package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transport_trip_stops", uniqueConstraints = @UniqueConstraint(columnNames = { "trip_id", "stop_id" }))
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
}
