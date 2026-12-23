package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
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
@Table(name = "notifications")
public class Notification {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;

  @Column(nullable = false, length = 50)
  private String type = "general";

  @Column(length = 50)
  private String action;

  @Column(name = "reference_id")
  private Integer referenceId;

  @Column(name = "target_type", nullable = false, length = 20)
  private String targetType = "org";

  @Column(name = "target_id")
  private Integer targetId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "extra_data", columnDefinition = "json")
  private Map<String, Object> extraData;

  @Column(name = "sent_by")
  private Integer sentBy;

  @Column(name = "push_sent")
  private Boolean pushSent = false;

  @Column(name = "email_sent")
  private Boolean emailSent = false;

  @Column(name = "created_at")
  private Instant createdAt;

  @PrePersist
  void stamp() {
    if (createdAt == null) createdAt = Instant.now();
    if (updatedAt == null) updatedAt = Instant.now();
  }
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PreUpdate
  void onUpdate() { updatedAt = Instant.now(); }

}
