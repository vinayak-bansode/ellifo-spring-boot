package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class HomeworkHandInRequestDto {
  @JsonProperty("homework_id") private Integer homeworkId;
}
