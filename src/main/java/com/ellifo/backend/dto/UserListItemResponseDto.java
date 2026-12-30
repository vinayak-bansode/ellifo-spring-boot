package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/** Compact user shape returned by the organization team list. */
public record UserListItemResponseDto(
    Integer id,
    @JsonProperty("first_name") String firstName,
    @JsonProperty("last_name") String lastName,
    String email,
    String phone,
    String role,
    Object permissions,
    @JsonProperty("organization_id") Integer organizationId,
    @JsonProperty("is_active") boolean active,
    @JsonProperty("digital_signature") String digitalSignature,
    Instant createdAt) {}
