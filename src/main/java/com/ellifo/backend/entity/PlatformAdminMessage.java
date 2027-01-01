package com.ellifo.backend.entity;

import com.ellifo.backend.constants.MessageChannel;
import com.ellifo.backend.constants.SentMessageStatus;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Audit history for messages composed in the restricted platform-admin panel. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sent_messages")
public class PlatformAdminMessage {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;
  @Column(nullable = false, length = 20)
  @Enumerated(EnumType.STRING)
  private MessageChannel channel;
  @Column(nullable = false, length = 255)
  private String recipient;
  @Column(length = 255)
  private String subject;
  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;
  @Column(nullable = false, length = 20)
  @Enumerated(EnumType.STRING)
  private SentMessageStatus status;
  @Column(length = 255)
  private String error;
  @Column(name = "sent_by", length = 255)
  private String sentBy;
  // Legacy history can reference deleted enquiries and templates; retain the raw IDs.
  @Column(name = "enquiry_id")
  private Integer enquiryId;
  @Column(name = "template_id")
  private Integer templateId;
  @Column(name = "template_name", length = 150)
  private String templateName;
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  void stamp() { if (createdAt == null) createdAt = Instant.now(); }
}
