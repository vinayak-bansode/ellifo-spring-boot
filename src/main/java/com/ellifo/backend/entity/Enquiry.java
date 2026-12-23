package com.ellifo.backend.entity;

import com.ellifo.backend.constants.EnquiryStatus;

import com.ellifo.backend.constants.EnquirySource;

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
@Table(name = "enquiries")
public class Enquiry {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "first_name", nullable = false, length = 100)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 100)
  private String lastName;

  @Column(nullable = false, length = 20)
  private String phone;

  @Column(length = 255)
  private String email;

  @Column(name = "student_name", length = 200)
  private String studentName;

  @Column(name = "enquiry_for_class", length = 50)
  private String enquiryForClass;

  @Column
  @Enumerated(EnumType.STRING)
  private EnquirySource source = EnquirySource.ONLINE;

  @Column
  @Enumerated(EnumType.STRING)
  private EnquiryStatus status = EnquiryStatus.NEW;

  @Column(columnDefinition = "TEXT")
  private String notes;

  @Column(name = "converted_admission_id")
  private Integer convertedAdmissionId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "form_data", columnDefinition = "json")
  private Map<String, Object> formData;

  @Column(name = "submitted_at")
  private Instant submittedAt;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  void create() {
    if (submittedAt == null) submittedAt = Instant.now();
    createdAt = updatedAt = Instant.now();
  }

  @PreUpdate
  void update() {
    updatedAt = Instant.now();
  }
}
