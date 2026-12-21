package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.TeacherStandardSubjectService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/teacher-standard-subjects")
@RequiredArgsConstructor
public class TeacherStandardSubjectController {
  private final TeacherStandardSubjectService service;

  @GetMapping
  @RequiresPermission("VIEW_TEACHER_ASSIGNMENT")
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

  @PostMapping
  @RequiresPermission("ADD_TEACHER_ASSIGNMENT")
  public ResponseEntity<ApiResponseDto<Map<String, Object>>> create(
      Authentication auth, @RequestBody Map<String, Object> body) {
    return service.create(userId(auth), body);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_TEACHER_ASSIGNMENT")
  public ApiResponseDto<Map<String, Object>> update(
      @PathVariable Integer id, @RequestBody Map<String, Object> body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_TEACHER_ASSIGNMENT")
  public ApiResponseDto<Map<String, Object>> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  private Integer userId(Authentication auth) {
    return Integer.valueOf(auth.getName());
  }
}
