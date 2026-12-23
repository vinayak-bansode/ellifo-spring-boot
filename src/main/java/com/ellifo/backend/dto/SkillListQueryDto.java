package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SkillListQueryDto {
  @BindParam("standard_id") private Integer standardId;
  @BindParam("subject_id") private Integer subjectId;
  private String search;
  private String type;
  private String level;
  @BindParam("is_active") private Boolean active;
  @BindParam("academic_year_id") private Integer academicYearId;
}
