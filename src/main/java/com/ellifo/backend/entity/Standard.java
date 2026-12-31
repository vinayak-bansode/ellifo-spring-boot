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
@Table(name = "standard")
public class Standard {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "class_name", nullable = false, length = 50)
  private String className;

  @Column(length = 20)
  private String section;

  @Column(length = 50)
  private String stream;

  @Column(name = "room_name", length = 100)
  private String roomName;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "academic_year_id")
  private AcademicYear academicYear;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getDisplayLabel() {
    return java.util.stream.Stream.of(className, section, stream)
        .filter(value -> value != null && !value.isBlank())
        .map(String::trim).collect(java.util.stream.Collectors.joining(" - "));
  }
}
