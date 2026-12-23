package com.ellifo.backend.dto;

import com.ellifo.backend.constants.SkillLevel;
import com.ellifo.backend.constants.SkillType;
import java.util.List;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.BindParam;
import jakarta.validation.constraints.NotBlank;

@Data
public class SkillRequestDto {
  @NotBlank private String name;
  private SkillType type = SkillType.Numeric;
  private SkillLevel level = SkillLevel.School;
  @JsonProperty("standard_id") @BindParam("standard_id") private Integer standardId;
  @JsonProperty("subject_id") @BindParam("subject_id") private Integer subjectId;
  private String description;
  private List<SkillOptionRequestDto> options;
  @JsonProperty("is_active") @BindParam("is_active") private Boolean active;
  @JsonProperty("is_published") @BindParam("is_published") private Boolean published;
}
