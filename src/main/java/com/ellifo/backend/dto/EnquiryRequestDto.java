package com.ellifo.backend.dto;

import com.ellifo.backend.constants.EnquirySource;
import com.ellifo.backend.constants.EnquiryStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import java.util.Map;

public record EnquiryRequestDto(
    @NotBlank(groups = ValidationGroups.Create.class) @Size(max = 100) @JsonProperty("first_name") String firstName,
    @NotBlank(groups = ValidationGroups.Create.class) @Size(max = 100) @JsonProperty("last_name") String lastName,
    @NotBlank(groups = ValidationGroups.Create.class) @Size(max = 20) String phone,
    String email,
    @JsonProperty("student_name") String studentName,
    @JsonProperty("enquiry_for_class") String enquiryForClass,
    EnquirySource source,
    EnquiryStatus status,
    String notes,
    @JsonProperty("form_data") Map<String, Object> formData) {}
