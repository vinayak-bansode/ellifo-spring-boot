package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import lombok.Data;

@Data
public class StudentMappedImportRequestDto {
  @JsonProperty("standard_id") private Integer standardId;
  private List<JsonNode> rows;
}
