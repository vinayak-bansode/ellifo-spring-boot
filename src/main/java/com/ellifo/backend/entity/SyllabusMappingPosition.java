package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "syllabus_mapping_positions",
    uniqueConstraints =
        @UniqueConstraint(
            name = "unique_syllabus_position",
            columnNames = {"mapping_id", "entity_type", "entity_id"}))
public class SyllabusMappingPosition {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "mapping_id", nullable = false)
  private Integer mappingId;

  @Column(name = "entity_type", nullable = false, length = 10)
  private String entityType;

  @Column(name = "entity_id", nullable = false)
  private Integer entityId;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder;
}
