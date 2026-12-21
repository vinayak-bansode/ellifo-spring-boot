package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.EnquiryService;
import java.util.Map;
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

  @GetMapping
  @RequiresPermission("VIEW_ENQUIRY")
  public ApiResponseDto<?> list(@RequestParam Map<String, String> q) {
    return service.list(q);
  }

  @PostMapping
  @RequiresPermission("ADD_ENQUIRY")
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody EnquiryRequestDto d) {
    return service.create(d);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_ENQUIRY")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_ENQUIRY")
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody EnquiryRequestDto d) {
    return service.update(id, d);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_ENQUIRY")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/{id}/convert-to-admission")
  @RequiresPermission("MANAGE_ENQUIRY")
  public ApiResponseDto<?> convert(@PathVariable Integer id) {
    return service.convert(id);
  }
}
