package com.ellifo.backend.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SkillResultRequestDto {
  @JsonProperty("student_id") @BindParam("student_id") private Integer studentId;
  @JsonProperty("skill_id") @BindParam("skill_id") private Integer skillId;
  private String term;
  private String value;
  private String comment;
  private JsonNode data;
}
