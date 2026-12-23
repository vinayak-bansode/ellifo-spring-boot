package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;

public record ContactEnquiryRequestDto(@NotBlank @Size(max = 150) String name, String email, String phone, String subject,
    String message, @JsonProperty("organization_name") String organizationName, String city,
    String address, @JsonProperty("maps_url") String mapsUrl, String source,
    @JsonProperty("extra_data") Map<String, Object> extraData) {
  @AssertTrue(message = "Email or phone is required")
  public boolean hasEmailOrPhone() {
    return email != null || phone != null;
  }
}
