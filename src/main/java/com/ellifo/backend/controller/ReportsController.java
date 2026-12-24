package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.ReportDownloadQueryDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.ReportsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
@RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
public class ReportsController {
  private final ReportsService service;

  @GetMapping("/list")
  public ApiResponseDto<?> list() {
    return service.list();
  }

  @GetMapping("/download/{reportKey}")
  public ResponseEntity<byte[]> download(
      @PathVariable String reportKey,
      @RequestParam(name = "academic_year_id", required = false) Integer academicYearId,
      @RequestParam(name = "standard_id", required = false) Integer standardId,
      @RequestParam(required = false) Integer month,
      @RequestParam(required = false) Integer year,
      @RequestParam(name = "date_from", required = false) String dateFrom,
      @RequestParam(name = "date_to", required = false) String dateTo) throws Exception {
    ReportDownloadQueryDto query = new ReportDownloadQueryDto();
    query.setAcademicYearId(academicYearId);
    query.setStandardId(standardId);
    query.setMonth(month);
    query.setYear(year);
    query.setDateFrom(dateFrom);
    query.setDateTo(dateTo);
    return service.download(reportKey, query);
  }
}
