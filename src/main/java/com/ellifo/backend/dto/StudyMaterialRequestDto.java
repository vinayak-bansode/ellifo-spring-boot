package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class StudyMaterialRequestDto {
  @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("subject_id") private Integer subjectId;
  @NotBlank @NotNull(groups = ValidationGroups.Create.class) private String title;
  private String description;
  @JsonProperty("material_type") private String materialType;
  @JsonProperty("link_url") private String linkUrl;
  @JsonProperty("file_url") private String fileUrl;
  @JsonProperty("file_name") private String fileName;
  @JsonProperty("file_type") private String fileType;
  @JsonProperty("file_size") private String fileSize;
}
