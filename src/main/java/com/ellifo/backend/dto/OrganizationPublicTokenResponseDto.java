package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OrganizationPublicTokenResponseDto(
    @JsonProperty("public_token") String publicToken,
    @JsonProperty("enquiry_url") String enquiryUrl,
    @JsonProperty("admission_url") String admissionUrl) {}
