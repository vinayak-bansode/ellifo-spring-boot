package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.AdmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admissions")
@RequiredArgsConstructor
public class AdmissionController {
  private final AdmissionService service;

  @GetMapping("/form-config")
  @RequiresPermission("VIEW_ADMISSION")
  public ApiResponseDto<?> form() {
    return service.formConfig();
  }

  @PutMapping("/form-config")
  @RequiresPermission("MANAGE_ADMISSION")
  public ApiResponseDto<?> updateForm(
      @jakarta.validation.Valid @RequestBody FormConfigurationRequestDto d) {
    return service.updateFormConfig(d);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @RequiresPermission("VIEW_ADMISSION")
  public ApiResponseDto<?> list(@jakarta.validation.Valid @ModelAttribute AdmissionListQueryDto query) {
    return service.list(query);
  }

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_ADMISSION")
  public ApiResponseDto<?> create(
      @org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody AdmissionRequestDto d) {
    return service.create(d);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_ADMISSION")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_ADMISSION")
  public ApiResponseDto<?> update(@PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody AdmissionRequestDto d) {
    return service.update(id, d);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_ADMISSION")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PatchMapping("/{id}/status")
  @RequiresPermission("EDIT_ADMISSION")
  public ApiResponseDto<?> status(
      @PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody AdmissionStatusRequestDto d) {
    return service.status(id, d);
  }

  @PostMapping("/{id}/convert-to-student")
  @RequiresPermission("MANAGE_ADMISSION")
  public ApiResponseDto<?> convertToStudent(@PathVariable Integer id) {
    return service.convertToStudent(id);
  }
}
