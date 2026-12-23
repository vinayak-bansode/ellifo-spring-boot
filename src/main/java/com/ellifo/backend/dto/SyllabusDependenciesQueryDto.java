package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SyllabusDependenciesQueryDto {
  @BindParam("entity_type") private String entityType;
  @BindParam("entity_id") private Integer entityId;
  @BindParam("mapping_id") private Integer mappingId;
  private String action = "EDIT";
}
