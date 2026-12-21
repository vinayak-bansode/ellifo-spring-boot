package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.Map;

public record AdmissionRequestDto(
    @JsonProperty("first_name") String firstName,
    @JsonProperty("last_name") String lastName,
    String phone,
    String email,
    @JsonProperty("date_of_birth") LocalDate dateOfBirth,
    String gender,
    @JsonProperty("class_applied") String classApplied,
    String status,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("source_enquiry_id") Integer sourceEnquiryId,
    String notes,
    @JsonProperty("form_data") Map<String, Object> formData) {}
