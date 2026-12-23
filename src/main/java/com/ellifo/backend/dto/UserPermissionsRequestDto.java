package com.ellifo.backend.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

@Data
public class UserPermissionsRequestDto {
  private Integer id;
  private String role;
  private JsonNode permissions;
}
