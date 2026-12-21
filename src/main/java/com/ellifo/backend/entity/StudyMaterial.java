package com.ellifo.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "study_materials")
public class StudyMaterial {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "academic_year_id", nullable = false)
  private Integer academicYearId;

  @Column(name = "standard_id", nullable = false)
  private Integer standardId;

  @Column(name = "subject_id", nullable = false)
  private Integer subjectId;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "material_type", nullable = false, length = 50)
  private String materialType = "FILE";

  @Column(name = "link_url", columnDefinition = "TEXT")
  private String linkUrl;

  @Column(name = "file_url", columnDefinition = "TEXT")
  private String fileUrl;

  @Column(name = "file_name", length = 255)
  private String fileName;

  @Column(name = "file_type", length = 100)
  private String fileType;

  @Column(name = "file_size", length = 50)
  private String fileSize;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
