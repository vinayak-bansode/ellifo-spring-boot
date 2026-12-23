package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class ElectiveStudentsRequestDto {
  @NotNull @JsonProperty("student_ids") private List<@NotNull Integer> studentIds;
}
