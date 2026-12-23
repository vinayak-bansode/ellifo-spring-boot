package com.ellifo.backend.dto;

import com.ellifo.backend.constants.AcademicPlannerStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AcademicPlannerStatusRequestDto {
  @NotNull private AcademicPlannerStatus status;
}
