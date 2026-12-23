package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.service.FamilyService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/family")
@RequiredArgsConstructor
public class FamilyController {
  private final FamilyService service;
  private final CurrentUserService currentUserService;

  @GetMapping("/children")
  public ApiResponseDto<?> children() {
    return service.children(currentUserService.academicYearId());
  }

  @GetMapping("/documents")
  public ApiResponseDto<?> documents(@RequestParam Integer student_id) {
    return service.documents(student_id);
  }

  @GetMapping("/documents/{id}/download")
  public ResponseEntity<Resource> download(@PathVariable Integer id) {
    return service.download(id);
  }

  @GetMapping("/attendance")
  public ApiResponseDto<?> attendance(@RequestParam Integer student_id,
      @RequestParam(required = false) Integer academic_year_id) {
    if (academic_year_id == null) academic_year_id = currentUserService.academicYearId();
    return service.attendance(student_id, academic_year_id);
  }
}
