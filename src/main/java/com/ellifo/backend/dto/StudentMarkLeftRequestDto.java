package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import lombok.Data;

@Data
public class StudentMarkLeftRequestDto {
  @JsonProperty("leaving_date") private LocalDate leavingDate;
  private String reason;
  @JsonProperty("leaving_reason") private String leavingReason;
}
