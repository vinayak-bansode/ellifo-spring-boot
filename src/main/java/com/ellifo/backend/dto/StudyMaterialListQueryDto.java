package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class StudyMaterialListQueryDto {
  @BindParam("academic_year_id") private Integer academicYearId;
  @BindParam("standard_id") private Integer standardId;
  @BindParam("subject_id") private Integer subjectId;
  @BindParam("teacher_id") private Integer teacherId;
  private String search;
  private Integer page;
  private Integer limit;
}
