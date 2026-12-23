package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class FcmTokenRequestDto {
  @NotBlank @JsonProperty("fcm_token") private String fcmToken;
}
