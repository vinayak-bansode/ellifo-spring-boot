package com.ellifo.backend.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ellifo.backend.entity.SubscriptionStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
public record SuperAdminExpiryRequestDto(@Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String date,
    @Min(0) @Max(3650) Integer days,
    @JsonProperty("subscription_status") SubscriptionStatus subscriptionStatus) {
  @AssertTrue(message = "Provide a valid date or number of days")
  public boolean hasDateOrDays() { return date != null || days != null; }
  @AssertTrue(message = "Invalid expiry date")
  public boolean hasValidDate() {
    if (date == null) return true;
    try { java.time.LocalDate.parse(date); return true; }
    catch (java.time.DateTimeException exception) { return false; }
  }
}
