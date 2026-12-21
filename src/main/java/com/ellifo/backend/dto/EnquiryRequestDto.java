package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import java.util.Map;

public record EnquiryRequestDto(
    @JsonProperty("first_name") String firstName,
    @JsonProperty("last_name") String lastName,
    String phone,
    String email,
    @JsonProperty("student_name") String studentName,
    @JsonProperty("enquiry_for_class") String enquiryForClass,
    String source,
    String status,
    String notes,
    @JsonProperty("form_data") Map<String, Object> formData) {}
