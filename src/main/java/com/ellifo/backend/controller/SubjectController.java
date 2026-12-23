package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SubjectRequestDto;
import com.ellifo.backend.dto.SubjectCopyRequestDto;
import com.ellifo.backend.dto.ElectiveStudentsRequestDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.SubjectService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/subjects")
public class SubjectController extends OrganizationScopedController {
  private final SubjectService subjectService;

  public SubjectController(CurrentUserService currentUserService, SubjectService subjectService) {
    super(currentUserService);
    this.subjectService = subjectService;
  }

  @GetMapping
  public ApiResponseDto<?> list(Authentication authentication) {
    return subjectService.listByOrganization(organizationId(authentication));
  }

  @PostMapping
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody SubjectRequestDto request) {
    if (request.getAcademicYearId() == null) request.setAcademicYearId(academicYearId());
    return subjectService.create(request);
  }

  @PostMapping("/copy")
  public ApiResponseDto<?> copy(@jakarta.validation.Valid @RequestBody SubjectCopyRequestDto request) {
    return subjectService.copyToStandard(request);
  }

  @PutMapping("/{id}")
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody SubjectRequestDto request) {
    return subjectService.update(id, request);
  }

  @GetMapping("/{id}/students")
  public ApiResponseDto<?> electiveStudents(@PathVariable Integer id) {
    return subjectService.electiveStudents(id);
  }

  @PutMapping("/{id}/students")
  public ApiResponseDto<?> assignElectiveStudents(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody ElectiveStudentsRequestDto request) {
    return subjectService.assignElectiveStudents(id, request);
  }

  @DeleteMapping("/{id}")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return subjectService.delete(id);
  }
}
