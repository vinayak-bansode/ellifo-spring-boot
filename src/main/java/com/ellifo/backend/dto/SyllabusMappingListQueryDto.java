package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SyllabusMappingListQueryDto {
  @BindParam("academic_year_id") private Integer academicYearId;
  @BindParam("syllabus_id") private Integer syllabusId;
  private String status;
  private Integer page = 1;
  private Integer limit = 50;
}
