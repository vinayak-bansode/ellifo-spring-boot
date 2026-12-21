package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.StudentImportExportService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/student-import-export")
@RequiredArgsConstructor
public class StudentImportExportController {
  private static final MediaType XLSX =
      MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
  private final StudentImportExportService service;

  @GetMapping("/template/{standard_id}")
  @RequiresPermission("ADD_STUDENT")
  public ResponseEntity<byte[]> template(@PathVariable Integer standard_id) {
    return download(
        service.templateForCurrentOrganization(standard_id),
        "student_template_" + standard_id + ".xlsx");
  }

  @GetMapping("/export/{standard_id}")
  @RequiresPermission("VIEW_STUDENT")
  public ResponseEntity<byte[]> export(@PathVariable Integer standard_id) {
    return download(
        service.exportForCurrentOrganization(standard_id),
        "students_export_" + standard_id + ".xlsx");
  }

  @PostMapping(value = "/import/{standard_id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> importStudents(
      @PathVariable Integer standard_id, @RequestParam("file") MultipartFile file) {
    return ApiResponseDto.success(
        "Student import completed", service.importForCurrentOrganization(standard_id, file));
  }

  @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> preview(@RequestParam("file") MultipartFile file) {
    return ApiResponseDto.success(
        "Import preview loaded", service.previewForCurrentOrganization(file));
  }

  @PostMapping("/import-mapped")
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> importMapped(@RequestBody Map<String, Object> body) {
    Object rows = body.get("rows");
    if (!(rows instanceof List<?> list)) throw new IllegalArgumentException("rows must be a list");
    Integer standardId = number(body.get("standard_id"));
    return ApiResponseDto.success(
        "Student import completed", service.importMappedForCurrentOrganization(standardId, list));
  }

  private ResponseEntity<byte[]> download(byte[] bytes, String filename) {
    return ResponseEntity.ok()
        .contentType(XLSX)
        .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
        .body(bytes);
  }

  private Integer number(Object value) {
    try {
      return value == null ? null : Integer.valueOf(String.valueOf(value));
    } catch (NumberFormatException exception) {
      throw new IllegalArgumentException("standard_id must be numeric");
    }
  }
}
