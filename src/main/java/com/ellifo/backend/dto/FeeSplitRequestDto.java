package com.ellifo.backend.dto;

import java.util.List;
import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

@Data
public class FeeSplitRequestDto {
  @Size(min = 2) private List<@Valid FeeSplitItemRequestDto> splits;
}
