package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AcademicPlannerListQueryDto;
import com.ellifo.backend.dto.AcademicPlannerRequestDto;
import com.ellifo.backend.dto.AcademicPlannerStatusRequestDto;
import com.ellifo.backend.dto.AcademicPlannerResponseDto;
import com.ellifo.backend.dto.PagedDataResponseDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AcademicPlannerService;
import com.ellifo.backend.service.CurrentUserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/academic-planner")
@RequiredArgsConstructor
public class AcademicPlannerController {
  private final AcademicPlannerService service;
  private final CurrentUserService currentUserService;

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<PagedDataResponseDto<AcademicPlannerResponseDto>> list(
      @Valid @ModelAttribute AcademicPlannerListQueryDto query) {
    if (query.getAcademicYearId() == null)
      query.setAcademicYearId(currentUserService.academicYearId());
    return service.list(query);
  }

  @GetMapping("/events/upcoming")
  public ApiResponseDto<?> upcoming(
      @RequestParam(defaultValue = "30") int days,
      @RequestParam(required = false) Integer academic_year_id) {
    if (academic_year_id == null)
      academic_year_id = currentUserService.academicYearId();
    return service.upcoming(days, academic_year_id);
  }

  @GetMapping("/holidays/list")
  public ApiResponseDto<?> holidays(
      @RequestParam int year,
      @RequestParam int month,
      @RequestParam(required = false) Integer academic_year_id) {
    if (academic_year_id == null)
      academic_year_id = currentUserService.academicYearId();
    return service.holidays(year, month, academic_year_id);
  }

  @GetMapping("/calendar/view")
  public ApiResponseDto<?> calendar(
      @RequestParam int year,
      @RequestParam int month,
      @RequestParam(required = false) Integer academic_year_id) {
    if (academic_year_id == null)
      academic_year_id = currentUserService.academicYearId();
    return service.calendar(year, month, academic_year_id);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @GetMapping("/email/{email}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> email(@PathVariable String email) {
    return service.byEmail(email);
  }

  @PostMapping({"", "/", "/create"})
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ResponseEntity<ApiResponseDto<?>> create(
      @org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody AcademicPlannerRequestDto body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @PutMapping("/{id}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> update(@PathVariable Integer id, @Valid @RequestBody AcademicPlannerRequestDto body) {
    return service.update(id, body);
  }

  @DeleteMapping("/delete")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR" })
  public ApiResponseDto<Void> delete(@NotEmpty @RequestParam List<Integer> ids) {
    return service.delete(ids);
  }

  @PatchMapping("/{id}/status")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> status(@PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody AcademicPlannerStatusRequestDto body) {
    return service.changeStatus(id, body.getStatus());
  }

  @PostMapping("/attachments/upload")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> upload(
      @NotEmpty @Size(max = 10) @RequestParam("files") List<MultipartFile> files) {
    return ApiResponseDto.success(service.upload(files));
  }
}
