package com.ellifo.backend.dto;

import com.ellifo.backend.constants.AdmissionStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdmissionRequestDto(
    @NotBlank(groups = ValidationGroups.Create.class) @Size(max = 100) @JsonProperty("first_name") String firstName,
    @NotBlank(groups = ValidationGroups.Create.class) @Size(max = 100) @JsonProperty("last_name") String lastName,
    @NotBlank(groups = ValidationGroups.Create.class) @Size(max = 20) String phone,
    String email,
    @JsonProperty("date_of_birth") LocalDate dateOfBirth,
    String gender,
    @JsonProperty("class_applied") String classApplied,
    AdmissionStatus status,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("source_enquiry_id") Integer sourceEnquiryId,
    String notes,
    @JsonProperty("form_data") Map<String, Object> formData) {}
