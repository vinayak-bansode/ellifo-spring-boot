package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class FeeSplitItemRequestDto {
  private String name;
  @NotNull @Positive private BigDecimal amount;
  @JsonProperty("due_date") private LocalDate dueDate;
}
