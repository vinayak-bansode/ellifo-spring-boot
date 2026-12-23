package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.ellifo.backend.entity.PaymentMode;
import lombok.Data;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class FeePaymentRequestDto {
  @NotNull(groups = ValidationGroups.Create.class) @Positive(groups = ValidationGroups.Create.class)
  @JsonProperty("student_fee_id") private Integer studentFeeId;
  @NotNull(groups = ValidationGroups.Create.class) @DecimalMin(value = "0.01", groups = ValidationGroups.Create.class)
  private BigDecimal amount;
  @NotNull(groups = ValidationGroups.Create.class) @JsonProperty("payment_date") private LocalDate paymentDate;
  @NotNull(groups = ValidationGroups.Create.class) @JsonProperty("payment_mode") private PaymentMode paymentMode;
  @JsonProperty("transaction_reference") private String transactionReference;
  private String notes;
}
