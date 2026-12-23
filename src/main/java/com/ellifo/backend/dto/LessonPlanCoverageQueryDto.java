package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class LessonPlanCoverageQueryDto {
  @BindParam("mapping_id") private Integer mappingId;
}
