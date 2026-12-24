package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Data
public class LessonPlanListQueryDto {
  private String status;
  @BindParam("academic_year_id") private Integer academicYearId;
  @BindParam("standard_id") private Integer standardId;
  @BindParam("subject_id") private Integer subjectId;
  @BindParam("teacher_id") private Integer teacherId;
  @BindParam("timetable_id") private Integer timetableId;
  @BindParam("start_date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate startDate;
  @BindParam("from_date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate fromDate;
  @BindParam("end_date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate endDate;
  @BindParam("to_date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate toDate;
  private String search;
  @NotNull @Min(1) private Integer page = 1;
  @NotNull @Min(1) @Max(100) private Integer limit = 20;
}
