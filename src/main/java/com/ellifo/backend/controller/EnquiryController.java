package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.EnquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/enquiries")
@RequiredArgsConstructor
public class EnquiryController {
  private final EnquiryService service;

  @GetMapping("/form-config")
  @RequiresPermission("VIEW_ENQUIRY")
  public ApiResponseDto<?> form() {
    return service.formConfig();
  }

  @PutMapping("/form-config")
  @RequiresPermission("MANAGE_ENQUIRY")
  public ApiResponseDto<?> updateForm(
      @jakarta.validation.Valid @RequestBody FormConfigurationRequestDto d) {
    return service.updateFormConfig(d);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @RequiresPermission("VIEW_ENQUIRY")
  public ApiResponseDto<?> list(@jakarta.validation.Valid @ModelAttribute EnquiryListQueryDto query) {
    return service.list(query);
  }

  @PostMapping({"", "/", "/create"})
  @RequiresPermission("ADD_ENQUIRY")
  public ApiResponseDto<?> create(@org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody EnquiryRequestDto d) {
    return service.create(d);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_ENQUIRY")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_ENQUIRY")
  public ApiResponseDto<?> update(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody EnquiryRequestDto d) {
    return service.update(id, d);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_ENQUIRY")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/{id}/convert-to-admission")
  @RequiresPermission("MANAGE_ENQUIRY")
  public ApiResponseDto<?> convertToAdmission(@PathVariable Integer id) {
    return service.convertToAdmission(id);
  }
}
