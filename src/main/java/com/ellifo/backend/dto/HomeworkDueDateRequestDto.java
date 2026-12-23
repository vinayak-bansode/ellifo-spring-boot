package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class HomeworkDueDateRequestDto {
  @JsonProperty("due_date") private String dueDate;
}
