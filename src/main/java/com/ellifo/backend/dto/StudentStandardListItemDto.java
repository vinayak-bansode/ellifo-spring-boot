package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record StudentStandardListItemDto(
    Integer id,
    @JsonProperty("first_name") String firstName,
    @JsonProperty("middle_name") String middleName,
    @JsonProperty("last_name") String lastName,
    String email,
    String phone,
    @JsonProperty("roll_number") String rollNumber,
    @JsonProperty("registration_number") String registrationNumber,
    @JsonProperty("admission_number") String admissionNumber,
    @JsonProperty("blood_group") String bloodGroup,
    String gender,
    String address,
    @JsonProperty("parent_name") String parentName,
    @JsonProperty("father_name") String fatherName,
    @JsonProperty("mother_name") String motherName,
    @JsonProperty("photo_url") String photoUrl,
    @JsonProperty("class_name") String className,
    String section,
    String stream,
    @JsonProperty("date_of_birth") LocalDate dateOfBirth,
    @JsonProperty("admission_date") LocalDate admissionDate,
    String status) {}
