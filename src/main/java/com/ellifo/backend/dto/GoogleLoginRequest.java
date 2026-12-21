package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GoogleLoginRequest(
        String idToken,
        String accessToken,
        @JsonProperty("organization_id") Integer organizationId
) {
}
