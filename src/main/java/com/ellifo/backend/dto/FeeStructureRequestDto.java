package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import lombok.Data;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class FeeStructureRequestDto {
  @NotBlank(groups = ValidationGroups.Create.class)
  @JsonProperty("fee_name") @JsonAlias("name") private String feeName;
  @NotNull(groups = ValidationGroups.Create.class)
  @DecimalMin(value = "0.01", groups = ValidationGroups.Create.class)
  private BigDecimal amount;
  private String rule;
  @JsonProperty("is_active") private Boolean active;
}
