package com.ellifo.backend.dto;

import java.util.List;
import lombok.Data;

@Data
public class BulkSkillResultsRequestDto {
  private List<SkillResultRequestDto> results;
}
