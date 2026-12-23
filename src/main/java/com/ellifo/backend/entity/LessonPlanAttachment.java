package com.ellifo.backend.entity;

import com.ellifo.backend.constants.LessonPlanVisibility;

import com.ellifo.backend.constants.LessonPlanAttachmentType;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lesson_plan_attachments")
public class LessonPlanAttachment {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "lesson_plan_id", nullable = false)
  private Integer lessonPlanId;

  @Column(name = "lesson_plan_item_id")
  private Integer lessonPlanItemId;

  @Column(
      name = "attachment_type",
      nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanAttachmentType attachmentType = LessonPlanAttachmentType.ATTACHMENT;

  @Column(nullable = false, length = 40)
  private String purpose = "ATTACHMENT";

  @Column(length = 255)
  private String title;

  @Column(name = "body_html", columnDefinition = "TEXT")
  private String bodyHtml;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(length = 2048)
  private String url;

  @Column(name = "video_id", length = 20)
  private String videoId;

  @Column(name = "file_key", length = 512)
  private String fileKey;

  @Column(name = "file_name", length = 255)
  private String fileName;

  @Column(name = "file_type", length = 100)
  private String fileType;

  @Column(name = "file_size")
  private Integer fileSize;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private LessonPlanVisibility visibility = LessonPlanVisibility.EVERYONE;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "updated_by")
  private Integer updatedBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) createdAt = now;
    if (updatedAt == null) updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}
