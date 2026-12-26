package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class StudentRequestDto {
  @JsonIgnore private final Map<String, Object> additionalFields = new LinkedHashMap<>();

  /** Preserves the extended Flutter student form fields in the student extra_data JSON column. */
  @JsonAnySetter
  public void addAdditionalField(String name, Object value) {
    additionalFields.put(name, value);
  }

  @JsonIgnore
  public Map<String, Object> getAdditionalFields() {
    return additionalFields;
  }

  @NotBlank(groups = ValidationGroups.Create.class)
  @JsonProperty("first_name") private String firstName;
  @JsonProperty("middle_name") private String middleName;
  @NotBlank(groups = ValidationGroups.Create.class)
  @JsonProperty("last_name") private String lastName;
  private String email;
  @NotBlank(groups = ValidationGroups.Create.class) private String phone;
  @JsonProperty("alternate_phone") @JsonAlias("alternatePhone") private String alternatePhone;
  @JsonProperty("date_of_birth") private LocalDate dateOfBirth;
  private String gender;
  @JsonProperty("blood_group") private String bloodGroup;
  @JsonProperty("aadhar_number") @JsonAlias("aadharNumber") private String aadharNumber;
  private String address;
  private String city;
  private String state;
  @JsonProperty("postal_code") private String postalCode;
  private String country;
  @JsonProperty("parent_name") private String parentName;
  @JsonProperty("parent_phone") private String parentPhone;
  @JsonProperty("parent_email") private String parentEmail;
  @JsonProperty("parent_occupation") private String parentOccupation;
  @JsonProperty("father_name") @JsonAlias("fatherName") private String fatherName;
  @JsonProperty("father_phone") @JsonAlias("fatherPhone") private String fatherPhone;
  @JsonProperty("father_email") @JsonAlias("fatherEmail") private String fatherEmail;
  @JsonProperty("father_occupation") @JsonAlias("fatherOccupation") private String fatherOccupation;
  @JsonProperty("mother_name") @JsonAlias("motherName") private String motherName;
  @JsonProperty("mother_phone") @JsonAlias("motherPhone") private String motherPhone;
  @JsonProperty("mother_email") @JsonAlias("motherEmail") private String motherEmail;
  @JsonProperty("mother_occupation") @JsonAlias("motherOccupation") private String motherOccupation;
  @JsonProperty("roll_number") private String rollNumber;
  @JsonProperty("registration_number") private String registrationNumber;
  @JsonProperty("class_name") private String className;
  private String section;
  private String stream;
  @JsonProperty("admission_date") private LocalDate admissionDate;
  @JsonProperty("admission_number") private String admissionNumber;
  @JsonProperty("enrollment_id") private String enrollmentId;
  @JsonProperty("standard_id") @JsonAlias("standardId") private Integer standardId;
  @JsonProperty("academic_year_id") @JsonAlias("academicYearId") private Integer academicYearId;
  @JsonProperty("is_active") @JsonAlias("isActive") private Boolean active;
  @JsonProperty("photo_url") @JsonAlias("photoUrl") private String photoUrl;
  @JsonProperty("profile_image") @JsonAlias("profileImage") private String profileImage;
  @JsonProperty("signature_url") @JsonAlias("signatureUrl") private String signatureUrl;
  private String remarks;
  private String status;
}
