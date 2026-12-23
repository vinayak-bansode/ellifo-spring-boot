package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import lombok.Data;
import com.ellifo.backend.entity.AcademicYearStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Data
public class AcademicYearRequestDto {
  @NotBlank(groups = ValidationGroups.Create.class)
  @Pattern(regexp = "\\d{4}-\\d{4}", groups = ValidationGroups.Create.class)
  private String name;
  @NotNull(groups = ValidationGroups.Create.class)
  @JsonProperty("start_date") private LocalDate startDate;
  @NotNull(groups = ValidationGroups.Create.class)
  @JsonProperty("end_date") private LocalDate endDate;
  @JsonProperty("is_current") private Boolean current;
  private AcademicYearStatus status;
  @JsonProperty("extra_data") private JsonNode extraData;

  @AssertTrue(message = "Start date must be before end date")
  public boolean isDateRangeValid() {
    return startDate == null || endDate == null || startDate.isBefore(endDate);
  }
}
