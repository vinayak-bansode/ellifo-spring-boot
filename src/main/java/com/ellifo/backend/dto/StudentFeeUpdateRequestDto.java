package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

@Data
public class StudentFeeUpdateRequestDto {
  private BigDecimal amount;
  @JsonProperty("due_date") private LocalDate dueDate;
  private String remarks;
}
