package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transport_student_assignments", uniqueConstraints = @UniqueConstraint(columnNames = { "organization_id",
        "student_id" }))
public class StudentTransport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;
    @Column(name = "student_id", nullable = false)
    private Integer studentId;
    @Column(name = "route_id", nullable = false)
    private Integer routeId;
    @Column(name = "stop_id", nullable = false)
    private Integer stopId;
    @Column(name = "trip_type", nullable = false, length = 10)
    private String tripType = "BOTH";
    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
