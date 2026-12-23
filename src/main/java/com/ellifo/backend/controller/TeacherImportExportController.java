package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.TeacherImportExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/teacher-import-export")
@RequiredArgsConstructor
@RequiresRole("ADMIN")
public class TeacherImportExportController {

  private final TeacherImportExportService service;

  @GetMapping("/template")
  public ResponseEntity<byte[]> template() throws Exception {
    return service.template();
  }

  @GetMapping("/export")
  public ResponseEntity<byte[]> export() throws Exception {
    return service.export();
  }

  @PostMapping(value = "/import", consumes = "multipart/form-data")
  public ApiResponseDto<?> importFile(@RequestParam("file") MultipartFile file) throws Exception {
    return service.importFile(file);
  }

}
