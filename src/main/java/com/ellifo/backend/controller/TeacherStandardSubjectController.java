package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherStandardSubjectRequestDto;
import com.ellifo.backend.dto.TeacherStandardSubjectResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.TeacherStandardSubjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/teacher-standard-subjects")
@RequiredArgsConstructor
public class TeacherStandardSubjectController {
  private final TeacherStandardSubjectService service;

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> list() {
    return service.listForCurrentOrganization();
  }

  @GetMapping("/me")
  public ApiResponseDto<?> mine() {
    return service.listForUser();
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_TEACHER_ASSIGNMENT")
  public ApiResponseDto<?> getById(@PathVariable Integer id) {
    return service.getById(id);
  }

  @PostMapping({"", "/", "/create"})
  @RequiresPermission("ADD_TEACHER_ASSIGNMENT")
  public ResponseEntity<ApiResponseDto<TeacherStandardSubjectResponseDto>> create(
      @org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody TeacherStandardSubjectRequestDto body) {
    return service.create(body);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_TEACHER_ASSIGNMENT")
  public ApiResponseDto<TeacherStandardSubjectResponseDto> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody TeacherStandardSubjectRequestDto body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_TEACHER_ASSIGNMENT")
  public ApiResponseDto<IdResponseDto> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

}
