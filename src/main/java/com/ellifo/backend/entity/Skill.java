package com.ellifo.backend.entity;

import com.ellifo.backend.constants.SkillLevel;

import com.ellifo.backend.constants.SkillType;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "skills",
    uniqueConstraints =
        @UniqueConstraint(
            name = "skills_organization_level_scope_unique",
            columnNames = {"organization_id", "name", "level", "standard_id", "subject_id"}))
public class Skill {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(nullable = false, length = 255)
  private String name;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private SkillType type = SkillType.Numeric;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private SkillLevel level = SkillLevel.School;

  @Column(name = "standard_id")
  private Integer standardId;

  @Column(name = "subject_id")
  private Integer subjectId;

  @Column(columnDefinition = "TEXT")
  private String description;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private List<Map<String, Object>> options;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @Column(name = "is_published", nullable = false)
  private boolean published;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @Column(name = "deleted_at")
  private Instant deletedAt;
}
