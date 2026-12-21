package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.ExamRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/exams")
@RequiredArgsConstructor
public class ExamController {
  private final ExamService service;

  @GetMapping
  public ApiResponseDto<?> list(
      @RequestParam(required = false) Integer academic_year_id,
      @RequestParam(required = false) Integer standard_id,
      @RequestParam(required = false) Integer subject_id) {
    return service.list(academic_year_id, standard_id, subject_id);
  }

  @PostMapping
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CREATED)
  @RequiresPermission("ADD_EXAM")
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody ExamRequestDto body) {
    return service.create(body.toMap());
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_EXAM")
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody ExamRequestDto body) {
    return service.update(id, body.toMap());
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_EXAM")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/{id}/publish-results")
  @RequiresPermission("EDIT_EXAM")
  public ApiResponseDto<?> publish(@PathVariable Integer id) {
    return service.publish(id);
  }
}
