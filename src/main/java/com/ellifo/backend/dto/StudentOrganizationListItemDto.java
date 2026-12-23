package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record StudentOrganizationListItemDto(
    Integer id,
    @JsonProperty("first_name") String firstName,
    @JsonProperty("middle_name") String middleName,
    @JsonProperty("last_name") String lastName,
    String email,
    String phone,
    @JsonProperty("date_of_birth") LocalDate dateOfBirth,
    String gender,
    @JsonProperty("class_name") String className,
    String section,
    String stream,
    @JsonProperty("admission_date") LocalDate admissionDate,
    @JsonProperty("organization_id") Integer organizationId,
    String status,
    @JsonProperty("is_active") Boolean active) {}
