package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class AdmissionListQueryDto {
  private String status;
  @BindParam("class_applied") private String classApplied;
  @BindParam("academic_year_id") private Integer academicYearId;
  private String name;
  private String phone;
  private Integer offset = 0;
  private Integer limit = 25;
}
