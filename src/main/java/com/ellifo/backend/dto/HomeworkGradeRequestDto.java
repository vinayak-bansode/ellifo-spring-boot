package com.ellifo.backend.dto;

import com.ellifo.backend.constants.HomeworkSubmissionStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class HomeworkGradeRequestDto {
  @JsonProperty("submission_id") private Integer submissionId;
  @JsonProperty("marks_obtained") private BigDecimal marksObtained;
  private String feedback;
  private HomeworkSubmissionStatus status;
}
