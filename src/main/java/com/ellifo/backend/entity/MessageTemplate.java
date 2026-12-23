package com.ellifo.backend.entity;

import com.ellifo.backend.constants.MessageChannel;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "message_templates")
public class MessageTemplate {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private MessageChannel channel;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(length = 255)
  private String subject;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @Column(name = "created_by", length = 255)
  private String createdBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
