package com.ellifo.backend.dto;

public record UserProfileResponse(
        Integer id,
        String firstName,
        String lastName,
        String email,
        String userType,
        String role,
        Integer organizationId,
        String organizationName,
        boolean verified,
        boolean mustChangePassword
) {}
