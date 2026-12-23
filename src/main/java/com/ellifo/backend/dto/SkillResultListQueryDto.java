package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SkillResultListQueryDto {
  @BindParam("academic_year_id") private Integer academicYearId;
  @BindParam("student_id") private Integer studentId;
  @BindParam("skill_id") private Integer skillId;
  private String term;
  @BindParam("standard_id") private Integer standardId;
  @BindParam("subject_id") private Integer subjectId;
}
