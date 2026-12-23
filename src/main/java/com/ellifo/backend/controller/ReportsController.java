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
      @PathVariable String reportKey, @jakarta.validation.Valid @ModelAttribute ReportDownloadQueryDto query) throws Exception {
    return service.download(reportKey, query);
  }
}
