package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.NotEmpty;

@Data
public class BulkFeeAssignmentRequestDto extends FeeAssignmentRequestDto {
  @NotEmpty @JsonProperty("student_ids") @JsonAlias("studentIds") private List<Integer> studentIds;
}
