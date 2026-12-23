package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

@Data
public class FeeAssignmentRequestDto {
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @JsonProperty("fee_structure_id") private Integer feeStructureId;
  private BigDecimal amount;
  @JsonProperty("custom_amount") private BigDecimal customAmount;
  @JsonProperty("start_date") private LocalDate startDate;
  @JsonProperty("due_date") private LocalDate dueDate;
  @JsonProperty("installment_name") private String installmentName;
  private String remarks;
}
