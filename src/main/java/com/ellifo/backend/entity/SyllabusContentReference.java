package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "syllabus_content_references")
public class SyllabusContentReference {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;
    @Column(name = "mapping_id", nullable = false)
    private Integer mappingId;
    @Column(name = "item_id")
    private Integer itemId;
    @Column(name = "block_id")
    private Integer blockId;
    @Column(name = "referrer_type", nullable = false, length = 50)
    private String referrerType;
    @Column(name = "referrer_id", nullable = false)
    private Integer referrerId;
    @Column(name = "is_historical", nullable = false)
    private boolean historical;
    @Column(name = "created_by")
    private Integer createdBy;
}
