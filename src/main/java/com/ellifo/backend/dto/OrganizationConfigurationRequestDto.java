package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class OrganizationConfigurationRequestDto {
  @NotBlank(groups = ValidationGroups.Create.class)
  @JsonProperty("config_type") private String configType;
  @NotNull(groups = {ValidationGroups.Create.class, ValidationGroups.Upsert.class})
  @JsonProperty("config_data") private JsonNode configData;
  private String description;
  @JsonProperty("is_active") private Boolean active;
  @NotNull private Integer id;
}
