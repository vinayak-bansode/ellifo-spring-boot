package com.ellifo.backend.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ellifo.backend.entity.SubscriptionStatus;
import jakarta.validation.constraints.NotNull;
public record SuperAdminSubscriptionRequestDto(@NotNull @JsonProperty("subscription_status") SubscriptionStatus subscriptionStatus) {}
