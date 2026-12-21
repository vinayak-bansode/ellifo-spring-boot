package com.ellifo.backend.entity;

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
@Table(name = "doc_templates")
public class DocTemplate {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(nullable = false)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "image_url")
  private String imageUrl;

  @Column(nullable = false)
  private String type;

  @Column(name = "is_favorite")
  private Boolean favorite = false;

  @Column(name = "is_premium")
  private Boolean premium = false;

  @Column(nullable = false)
  private String category;

  private String status = "ACTIVE";

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private List<String> tags;

  @Column(name = "created_by")
  private String createdBy;

  @Column(name = "display_name")
  private String displayName;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "schema_data", columnDefinition = "json")
  private Map<String, Object> schemaData;

  @Column(name = "organization_id")
  private Integer organizationId;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
