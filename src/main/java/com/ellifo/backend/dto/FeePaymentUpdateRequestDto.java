package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class FeePaymentUpdateRequestDto {
  private String notes;
  @JsonProperty("transaction_reference") private String transactionReference;
}
