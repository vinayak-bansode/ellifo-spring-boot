package com.ellifo.backend.dto;

import lombok.Data;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.BindParam;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.ellifo.backend.constants.AcademicPlannerPriority;
import com.ellifo.backend.constants.AcademicPlannerStatus;
import com.ellifo.backend.constants.AcademicPlannerType;

@Data
public class AcademicPlannerListQueryDto {
  @BindParam("academic_year_id")
  private Integer academicYearId;
  private String type = "All";
  private String status = "All";
  private String priority = "All";
  private String search;
  @BindParam("start_date")
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate startDate;
  @BindParam("end_date")
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate endDate;
  @Min(1)
  private Integer page = 1;
  @Min(1)
  @Max(500)
  private Integer limit = 20;

  public AcademicPlannerType getTypeFilter() {
    return "All".equalsIgnoreCase(type) ? null : AcademicPlannerType.valueOf(type);
  }

  public AcademicPlannerStatus getStatusFilter() {
    return "All".equalsIgnoreCase(status) ? null : AcademicPlannerStatus.valueOf(status);
  }

  public AcademicPlannerPriority getPriorityFilter() {
    return "All".equalsIgnoreCase(priority) ? null : AcademicPlannerPriority.valueOf(priority);
  }

  public void setType(String type) {
    this.type = type == null ? "All" : type;
  }

  public void setStatus(String status) {
    this.status = status == null ? "All" : status;
  }

  public void setPriority(String priority) {
    this.priority = priority == null ? "All" : priority;
  }
}
