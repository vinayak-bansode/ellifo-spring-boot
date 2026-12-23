package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import lombok.Data;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class FeeWaiveRequestDto {
  @NotNull @JsonProperty("student_fee_id") private Integer studentFeeId;
  @NotNull @Positive private BigDecimal amount;
  private String reason;
}
