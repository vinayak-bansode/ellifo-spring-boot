package com.ellifo.backend.dto;

import java.util.List;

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
    boolean mustChangePassword,
    List<Object> permissions) {}
