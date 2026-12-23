package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.Map;

/** Stable student fields returned by student lookup and mutation endpoints. */
public record StudentResponseDto(
    Integer id,
    @JsonProperty("first_name") String firstName,
    @JsonProperty("middle_name") String middleName,
    @JsonProperty("last_name") String lastName,
    String email,
    String phone,
    @JsonProperty("alternate_phone") String alternatePhone,
    @JsonProperty("date_of_birth") LocalDate dateOfBirth,
    String gender,
    @JsonProperty("blood_group") String bloodGroup,
    String address,
    String city,
    String state,
    @JsonProperty("postal_code") String postalCode,
    String country,
    @JsonProperty("parent_name") String parentName,
    @JsonProperty("parent_phone") String parentPhone,
    @JsonProperty("parent_email") String parentEmail,
    @JsonProperty("roll_number") String rollNumber,
    @JsonProperty("registration_number") String registrationNumber,
    @JsonProperty("class_name") String className,
    String section,
    String stream,
    @JsonProperty("admission_date") LocalDate admissionDate,
    @JsonProperty("admission_number") String admissionNumber,
    @JsonProperty("enrollment_id") String enrollmentId,
    @JsonProperty("photo_url") String photoUrl,
    @JsonProperty("profile_image") String profileImage,
    String remarks,
    String status,
    @JsonProperty("is_active") Boolean active,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("extra_data") Map<String, Object> extraData) {}
