package com.ellifo.backend.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SkillResultPublishRequestDto {
  @JsonProperty("skill_id") @BindParam("skill_id") private Integer skillId;
  @JsonProperty("is_published") @BindParam("is_published") private Boolean published;
}
