package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.ExamRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.ExamService;
import com.ellifo.backend.service.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/exams")
@RequiredArgsConstructor
public class ExamController {
  private final ExamService service;
  private final CurrentUserService currentUserService;

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> list(
      @RequestParam(required = false) Integer academic_year_id,
      @RequestParam(required = false) Integer standard_id,
      @RequestParam(required = false) Integer subject_id) {
    return service.list(academicYearId(academic_year_id), standard_id, subject_id);
  }

  @PostMapping({"", "/", "/create"})
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CREATED)
  @RequiresPermission(value = "ADD_EXAM", allowScoped = true)
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody ExamRequestDto body) {
    ExamRequestDto request = new ExamRequestDto(
        academicYearId(body.academic_year_id()), body.standard_id(), body.subject_id(), body.title(),
        body.exam_code(), body.exam_type(), body.description(), body.max_marks(), body.start_date(),
        body.end_date(), body.result_publish_date(), body.status());
    return service.create(request);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission(value = "EDIT_EXAM", allowScoped = true)
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody ExamRequestDto body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission(value = "DELETE_EXAM", allowScoped = true)
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/{id}/publish-results")
  @RequiresPermission(value = "EDIT_EXAM", allowScoped = true)
  public ApiResponseDto<?> publish(@PathVariable Integer id) {
    return service.publish(id);
  }

  private Integer academicYearId(Integer requestedYearId) {
    Integer yearId = requestedYearId == null ? currentUserService.academicYearId() : requestedYearId;
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year is required");
    return yearId;
  }
}
