package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class OnlineTestResultsQueryDto {
  @BindParam("student_id") private Integer studentId;
}
