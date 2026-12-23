package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class ReportDownloadQueryDto {
  @BindParam("academic_year_id") private Integer academicYearId;
  @BindParam("standard_id") private Integer standardId;
  private Integer month;
  private Integer year;
  @BindParam("date_from") private String dateFrom;
  @BindParam("date_to") private String dateTo;

  public boolean hasValue(String name) {
    return switch (name) {
      case "academic_year_id" -> academicYearId != null;
      case "standard_id" -> standardId != null;
      case "month" -> month != null;
      case "year" -> year != null;
      case "date_from" -> dateFrom != null && !dateFrom.isBlank();
      case "date_to" -> dateTo != null && !dateTo.isBlank();
      default -> false;
    };
  }
}
