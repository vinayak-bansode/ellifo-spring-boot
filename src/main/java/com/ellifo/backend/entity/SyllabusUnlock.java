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
    name = "syllabus_unlocks",
    uniqueConstraints =
        @UniqueConstraint(
            name = "unique_syllabus_unlock",
            columnNames = {"mapping_id", "item_id"}))
public class SyllabusUnlock {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "mapping_id", nullable = false)
  private Integer mappingId;

  @Column(name = "item_id", nullable = false)
  private Integer itemId;

  @Column(name = "created_by")
  private Integer createdBy;
}
