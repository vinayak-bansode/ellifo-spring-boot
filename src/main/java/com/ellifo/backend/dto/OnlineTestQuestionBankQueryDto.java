package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class OnlineTestQuestionBankQueryDto {
  @BindParam("subject_id") private Integer subjectId;
  private String search;
  @BindParam("exclude_test_id") private Integer excludeTestId;
}
