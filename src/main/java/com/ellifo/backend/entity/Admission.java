package com.ellifo.backend.entity;

import com.ellifo.backend.constants.AdmissionStatus;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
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
@Table(name = "admissions")
public class Admission {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "organization_id", nullable = false)
  private Integer organizationId;

  @Column(name = "academic_year_id")
  private Integer academicYearId;

  @Column(name = "first_name", nullable = false, length = 100)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 100)
  private String lastName;

  @Column(nullable = false, length = 20)
  private String phone;

  @Column(length = 255)
  private String email;

  @Column(name = "date_of_birth")
  private LocalDate dateOfBirth;

  @Column(length = 20)
  private String gender;

  @Column(name = "class_applied", length = 50)
  private String classApplied;

  @Column
  @Enumerated(EnumType.STRING)
  private AdmissionStatus status = AdmissionStatus.PENDING;

  @Column(name = "standard_id")
  private Integer standardId;

  @Column(name = "source_enquiry_id")
  private Integer sourceEnquiryId;

  @Column(name = "converted_student_id")
  private Integer convertedStudentId;

  @Column(name = "reviewed_by")
  private Integer reviewedBy;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(columnDefinition = "TEXT")
  private String notes;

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
