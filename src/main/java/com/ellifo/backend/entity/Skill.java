package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "skills", uniqueConstraints = @UniqueConstraint(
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
    @Column(nullable = false, columnDefinition="ENUM('Alphabetic','Behavior','Numeric')")
    private String type = "Numeric";
    @Column(nullable = false, columnDefinition="ENUM('School','Class','Subject')")
    private String level = "School";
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
