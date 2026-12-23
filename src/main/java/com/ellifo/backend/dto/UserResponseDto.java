package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/** User fields exposed by the user CRUD endpoints. */
public record UserResponseDto(
    Integer id,
    @JsonProperty("first_name") String firstName,
    @JsonProperty("last_name") String lastName,
    String email,
    String phone,
    String role,
    Object permissions,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("is_active") boolean active,
    String avatarUrl,
    @JsonProperty("digital_signature") String digitalSignature,
    @JsonProperty("last_login") Instant lastLogin,
    Instant createdAt) {}
