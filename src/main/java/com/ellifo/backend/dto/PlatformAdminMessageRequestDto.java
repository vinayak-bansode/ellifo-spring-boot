package com.ellifo.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PlatformAdminMessageRequestDto(
    @NotBlank @Size(max = 10000) String to,
    @Size(max = 255) String subject,
    @NotBlank @Size(max = 10000) String body,
    @Positive Integer enquiryId,
    @Positive Integer organizationId,
    @Positive Integer templateId) {}
