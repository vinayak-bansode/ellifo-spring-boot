package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class TeacherStandardSubjectRequestDto {
  @NotNull(groups = ValidationGroups.Create.class)
  @JsonProperty("user_id") private Integer userId;
  @NotBlank(groups = ValidationGroups.Create.class)
  private String type;
  @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("subject_id") private Integer subjectId;
  @JsonProperty("class_teacher") private Boolean classTeacher;
}
