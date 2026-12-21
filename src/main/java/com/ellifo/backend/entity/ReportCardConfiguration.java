package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "report_card_configurations", uniqueConstraints = @UniqueConstraint(name = "unique_report_card_configuration", columnNames = {
        "organization_id", "academic_year_id", "template_id", "standard_id" }))
public class ReportCardConfiguration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;
    @Column(name = "academic_year_id")
    private Integer academicYearId;
    @Column(name = "template_id", nullable = false)
    private Integer templateId;
    @Column(name = "standard_id", nullable = false)
    private Integer standardId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_data", nullable = false, columnDefinition = "json")
    private Map<String, Object> configData;
    @Column(name = "is_published", nullable = false)
    private boolean published;
    @Column(name = "created_by")
    private Integer createdBy;
    @Column(name = "updated_by")
    private Integer updatedBy;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "updated_at")
    private Instant updatedAt;
}
