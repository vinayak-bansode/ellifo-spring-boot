package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Data
public class UserUpsertRequestDto {
  private Integer id;
  @NotBlank @Size(max = 100) @JsonProperty("first_name") private String firstName;
  @NotBlank @Size(max = 100) @JsonProperty("last_name") private String lastName;
  @NotBlank @Email @Size(max = 255) private String email;
  private String phone;
  private String role;
  private String password;
  @JsonProperty("is_active") private Boolean active;
  private JsonNode permissions;
}
