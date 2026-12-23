package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class DriveConfigurationRequestDto {
  @NotBlank @JsonProperty("authCode") private String authCode;
  @NotBlank @JsonProperty("redirectUri") private String redirectUri;
}
