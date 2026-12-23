package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class OnlineTestListQueryDto {
  @BindParam("standard_id") private Integer standardId;
  @BindParam("subject_id") private Integer subjectId;
  private String status;
  @BindParam("student_id") private Integer studentId;
}
