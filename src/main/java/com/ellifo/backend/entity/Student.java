package com.ellifo.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "students")
public class Student {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "middle_name", length = 100)
    private String middleName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 255)
    private String email;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(name = "alternate_phone", length = 20)
    private String alternatePhone;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 20)
    private String gender;

    @Column(name = "blood_group", length = 10)
    private String bloodGroup;

    @Column(name = "aadhar_number", length = 50)
    private String aadharNumber;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(length = 100)
    private String country;

    @Column(name = "parent_name", length = 100)
    private String parentName;

    @Column(name = "parent_phone", length = 20)
    private String parentPhone;

    @Column(name = "parent_email", length = 255)
    private String parentEmail;

    @Column(name = "parent_occupation", length = 100)
    private String parentOccupation;

    @Column(name = "father_name", length = 100)
    private String fatherName;
    @Column(name = "father_phone", length = 20)
    private String fatherPhone;
    @Column(name = "father_email", length = 255)
    private String fatherEmail;
    @Column(name = "father_occupation", length = 100)
    private String fatherOccupation;
    @Column(name = "mother_name", length = 100)
    private String motherName;
    @Column(name = "mother_phone", length = 20)
    private String motherPhone;
    @Column(name = "mother_email", length = 255)
    private String motherEmail;
    @Column(name = "mother_occupation", length = 100)
    private String motherOccupation;

    @Column(name = "roll_number", length = 50)
    private String rollNumber;

    @Column(name = "registration_number", length = 50)
    private String registrationNumber;

    @Column(name = "class_name", length = 50)
    private String className;

    @Column(length = 50)
    private String section;

    @Column(length = 50)
    private String stream;

    @Column(name = "admission_date", nullable = false)
    private LocalDate admissionDate;

    @Column(name = "admission_number", length = 50)
    private String admissionNumber;

    @Column(name = "enrollment_id", length = 100)
    private String enrollmentId;

    @Column(name = "profile_image", length = 500)
    private String profileImage;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "signature_url", length = 500)
    private String signatureUrl;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extra_data")
    private Map<String, Object> extraData;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(name = "status", length = 50)
    private String status = "ACTIVE";

    @Column(name = "is_active")
    private Boolean active = true;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

}
