package com.ellifo.backend.dto;

import com.ellifo.backend.entity.AcademicYearStatus;
import java.time.LocalDate;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class AcademicYearListQueryDto {
  private AcademicYearStatus status;
  @BindParam("start_date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate startDate;
  @BindParam("end_date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate endDate;
}
