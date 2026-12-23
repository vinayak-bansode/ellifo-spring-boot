package com.ellifo.backend.dto;

import com.ellifo.backend.constants.AcademicPlannerPriority;
import com.ellifo.backend.constants.AcademicPlannerStatus;
import com.ellifo.backend.constants.AcademicPlannerType;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AcademicPlannerRequestDto {
  @NotNull(groups = ValidationGroups.Create.class)
  private AcademicPlannerType type;
  @NotBlank(groups = ValidationGroups.Create.class)
  private String title;
  private String body;
  @JsonProperty("start_date") private String startDate;
  @JsonProperty("end_date") private String endDate;
  private String location;
  private AcademicPlannerPriority priority;
  private AcademicPlannerStatus status;
  private JsonNode attachments;
  @JsonProperty("is_recurring") private Boolean recurring;
  @JsonProperty("recurrence_rule") private JsonNode recurrenceRule;
  @JsonProperty("target_audience") private List<Integer> targetAudience;
  @JsonProperty("color_code") private String colorCode;
}
