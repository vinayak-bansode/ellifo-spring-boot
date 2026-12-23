package com.ellifo.backend.dto;

public record SuperAdminOtpVerifiedResponseDto(boolean success, String email, String token) {}
