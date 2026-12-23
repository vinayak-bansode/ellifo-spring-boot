package com.ellifo.backend.dto;

import com.ellifo.backend.entity.SubscriptionStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record SuperAdminOrganizationDto(
    Integer id,
    String name,
    String email,
    String phone,
    String city,
    String state,
    @JsonProperty("is_active") boolean active,
    @JsonProperty("subscription_status") SubscriptionStatus subscriptionStatus,
    @JsonProperty("trial_ends_at") Instant trialEndsAt,
    @JsonProperty("max_students") Integer maxStudents,
    @JsonProperty("student_count") long studentCount,
    @JsonProperty("teacher_count") long teacherCount,
    @JsonProperty("owner_email") String ownerEmail) {}
