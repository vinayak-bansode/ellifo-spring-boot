package com.ellifo.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record OtpRequest(@NotBlank @Email String email, String type, String otp, String code,
                         String newPassword) {
    public String providedCode() { return otp == null ? code : otp; }
}
