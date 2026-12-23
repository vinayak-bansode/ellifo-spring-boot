package com.ellifo.backend.dto;
import jakarta.validation.constraints.NotBlank;
public record SuperAdminRoleResetRequestDto(@NotBlank String role) {}
