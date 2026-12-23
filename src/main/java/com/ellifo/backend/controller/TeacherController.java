package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.TeacherManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/teachers")
@RequiredArgsConstructor
public class TeacherController {
  private final TeacherManagementService service;

  @GetMapping
  @RequiresPermission("VIEW_TEACHER")
  public ApiResponseDto<?> list() {
    return service.list();
  }

  @GetMapping("/{userId}")
  public ApiResponseDto<?> get(@PathVariable Integer userId) {
    if (!userId.equals(service.currentUserId())) return service.get(userId, true);
    return service.get(userId, false);
  }

  @PutMapping("/{userId}")
  @RequiresPermission("EDIT_TEACHER")
  public ApiResponseDto<?> update(
      @PathVariable Integer userId, @jakarta.validation.Valid @RequestBody TeacherRequestDto body) {
    return service.update(userId, body);
  }

  @PostMapping("/{userId}/exit")
  @RequiresPermission("DELETE_TEACHER")
  public ApiResponseDto<?> exit(
      @PathVariable Integer userId, @jakarta.validation.Valid @RequestBody(required = false) TeacherRequestDto body) {
    return service.exit(userId, body == null ? new TeacherRequestDto() : body);
  }

  @PostMapping("/{userId}/rejoin")
  @RequiresPermission("EDIT_TEACHER")
  public ApiResponseDto<?> rejoin(@PathVariable Integer userId) {
    return service.rejoin(userId);
  }
}
