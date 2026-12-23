package com.ellifo.backend.dto;

import com.ellifo.backend.entity.SubscriptionStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;

/** Stable organization API fields; JSON configuration payloads retain their flexible schema. */
public record OrganizationResponseDto(
    Integer id,
    String name,
    String slug,
    String email,
    String phone,
    String website,
    String address,
    String city,
    String state,
    String country,
    @JsonProperty("postal_code") String postalCode,
    @JsonProperty("organization_type") String organizationType,
    @JsonProperty("udise_code") String udiseCode,
    @JsonProperty("affiliation_number") String affiliationNumber,
    @JsonProperty("gst_number") String gstNumber,
    @JsonProperty("pan_number") String panNumber,
    @JsonProperty("logo_url") String logoUrl,
    @JsonProperty("stamp_url") String stampUrl,
    @JsonProperty("principal_signature_url") String principalSignatureUrl,
    String description,
    @JsonProperty("is_active") boolean active,
    @JsonProperty("is_trial") Boolean trial,
    @JsonProperty("trial_ends_at") Instant trialEndsAt,
    @JsonProperty("subscription_status") SubscriptionStatus subscriptionStatus,
    @JsonProperty("current_academic_year_id") Integer currentAcademicYearId,
    @JsonProperty("extra_data") Map<String, Object> extraData,
    Map<String, Object> features,
    @JsonProperty("created_at") Instant createdAt,
    @JsonProperty("updated_at") Instant updatedAt) {}
