package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record OtpRequest(
    @NotBlank @Email String email, String type, String otp, String code, String newPassword,
    @JsonProperty("organization_id") @JsonAlias("organizationId") Integer organizationId) {
  public String providedCode() {
    return otp == null ? code : otp;
  }
}
