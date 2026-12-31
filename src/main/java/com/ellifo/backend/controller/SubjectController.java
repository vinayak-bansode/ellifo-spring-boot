package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.service.*;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/subjects")
public class SubjectController extends OrganizationScopedController {
  private final SubjectService subjectService;

  public SubjectController(
      CurrentUserService currentUserService,
      SubjectService subjectService) {
    super(currentUserService);
    this.subjectService = subjectService;
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<?> list(Authentication authentication) {
    return subjectService.listByOrganization(organizationId(authentication));
  }

  @PostMapping({"", "/", "/create"})
  @ResponseBody
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody SubjectRequestDto request) {
    if (request.getAcademicYearId() == null) request.setAcademicYearId(academicYearId());
    return subjectService.create(request);
  }

  @PostMapping("/copy")
  @ResponseBody
  public ApiResponseDto<?> copy(@jakarta.validation.Valid @RequestBody SubjectCopyRequestDto request) {
    return subjectService.copyToStandard(request);
  }

  @PutMapping("/{id}")
  @ResponseBody
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody SubjectRequestDto request) {
    return subjectService.update(id, request);
  }

  @GetMapping("/{id}/students")
  @ResponseBody
  public ApiResponseDto<?> electiveStudents(@PathVariable Integer id) {
    return subjectService.electiveStudents(id);
  }

  @PutMapping("/{id}/students")
  @ResponseBody
  public ApiResponseDto<?> assignElectiveStudents(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody ElectiveStudentsRequestDto request) {
    return subjectService.assignElectiveStudents(id, request);
  }

  @DeleteMapping("/{id}")
  @ResponseBody
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return subjectService.delete(id);
  }
}
