package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
public class StudentMappedImportRequestDto {
  @JsonProperty("standard_id") private Integer standardId;
  private List<Map<String, Object>> rows;
}
