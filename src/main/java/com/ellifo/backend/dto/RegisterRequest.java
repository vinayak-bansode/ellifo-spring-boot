package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record RegisterRequest(@Valid UserInput user, @Valid OrganizationInput organization) {
    public record UserInput(
            @JsonProperty("first_name") @NotBlank @Size(max = 100) String firstName,
            @JsonProperty("last_name") @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @Size(max = 20) String phone,
            @JsonProperty("user_type") String userType) {
    }

    public record OrganizationInput(
            @NotBlank @Size(max = 255) String name,
            @NotBlank(message = "School code is required")
            @Size(min = 2, max = 6, message = "School code must be 2–6 characters")
            @Pattern(regexp = "[a-z0-9][a-z0-9-]{0,4}[a-z0-9]",
                    message = "School code must use lowercase letters, numbers, or internal hyphens") String slug,
            @Size(max = 500) String website,
            @Size(max = 100) String city,
            @Size(max = 100) String state,
            @Size(max = 100) String country,
            @JsonProperty("postal_code") @Size(max = 20) String postalCode,
            @JsonProperty("udise_code") @Size(max = 50) String udiseCode,
            @JsonProperty("organization_type") String organizationType,
            @JsonProperty("extra_data") Map<String, Object> extraData) {
    }
}
