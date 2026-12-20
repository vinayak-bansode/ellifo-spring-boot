package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "organizations", uniqueConstraints = {
        @UniqueConstraint(name = "udise_code", columnNames = "udise_code"),
        @UniqueConstraint(name = "gst_number", columnNames = "gst_number"),
        @UniqueConstraint(name = "pan_number", columnNames = "pan_number"),
        @UniqueConstraint(name = "unique_organization_slug", columnNames = "slug"),
        @UniqueConstraint(name = "unique_public_token", columnNames = "public_token")
})
@SQLDelete(sql = "UPDATE organizations SET deleted_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public class Organization extends BaseEntity {
    @Column(nullable = false, length = 255)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(length = 500)
    private String website;

    @Column(length = 500)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String country;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(name = "organization_type", nullable = false, length = 50)
    private String organizationType = "SCHOOL";

    @Column(name = "udise_code", length = 50)
    private String udiseCode;

    @Column(name = "affiliation_number", length = 100)
    private String affiliationNumber;

    @Column(name = "gst_number", length = 50)
    private String gstNumber;

    @Column(name = "pan_number", length = 50)
    private String panNumber;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "stamp_url", length = 500)
    private String stampUrl;

    @Column(name = "principal_signature_url", length = 500)
    private String principalSignatureUrl;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "credit_balance", nullable = false)
    private int creditBalance = 0;

    @Column(name = "is_trial", nullable = true)
    private Boolean trial = true;

    @Column(name = "trial_ends_at")
    private Instant trialEndsAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_status")
    private SubscriptionStatus subscriptionStatus = SubscriptionStatus.TRIAL;

    // The academic_years entity is intentionally outside this starter's scope.
    @Column(name = "current_academic_year_id")
    private Integer currentAcademicYearId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extra_data")
    private Map<String, Object> extraData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features")
    private Map<String, Object> features;

    @Column(name = "max_students")
    private Integer maxStudents;

    @Column(length = 63)
    private String slug;

    @Column(name = "public_token", length = 36, columnDefinition = "CHAR(36)")
    private String publicToken = UUID.randomUUID().toString();

    @Column(name = "deleted_at")
    private Instant deletedAt;
}
