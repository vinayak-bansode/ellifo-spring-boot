package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class StudentRequestDto {
  @NotBlank(groups = ValidationGroups.Create.class)
  @JsonProperty("first_name") private String firstName;
  @JsonProperty("middle_name") private String middleName;
  @NotBlank(groups = ValidationGroups.Create.class)
  @JsonProperty("last_name") private String lastName;
  private String email;
  @NotBlank(groups = ValidationGroups.Create.class) private String phone;
  @JsonProperty("alternate_phone") private String alternatePhone;
  @JsonProperty("date_of_birth") private LocalDate dateOfBirth;
  private String gender;
  @JsonProperty("blood_group") private String bloodGroup;
  private String address;
  private String city;
  private String state;
  @JsonProperty("postal_code") private String postalCode;
  private String country;
  @JsonProperty("parent_name") private String parentName;
  @JsonProperty("parent_phone") private String parentPhone;
  @JsonProperty("parent_email") private String parentEmail;
  @JsonProperty("parent_occupation") private String parentOccupation;
  @JsonProperty("roll_number") private String rollNumber;
  @JsonProperty("registration_number") private String registrationNumber;
  @JsonProperty("class_name") private String className;
  private String section;
  private String stream;
  @JsonProperty("admission_date") private LocalDate admissionDate;
  @JsonProperty("admission_number") private String admissionNumber;
  @JsonProperty("enrollment_id") private String enrollmentId;
  private String remarks;
  private String status;
}
