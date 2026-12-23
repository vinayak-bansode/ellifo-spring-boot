package com.ellifo.backend.dto;

import com.ellifo.backend.constants.HomeworkStatus;
import com.ellifo.backend.constants.HomeworkSubmissionType;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class HomeworkRequestDto {
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @NotNull(groups = ValidationGroups.Create.class) @Positive(groups = ValidationGroups.Create.class)
  @JsonProperty("standard_id") private Integer standardId;
  @NotNull(groups = ValidationGroups.Create.class) @Positive(groups = ValidationGroups.Create.class)
  @JsonProperty("subject_id") private Integer subjectId;
  @NotBlank(groups = ValidationGroups.Create.class) private String title;
  private String description;
  @JsonProperty("due_date") private String dueDate;
  @JsonProperty("total_marks") private Integer totalMarks;
  @JsonProperty("submission_type") private HomeworkSubmissionType submissionType;
  private HomeworkStatus status;
}
