package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.LessonPlanCoverageQueryDto;
import com.ellifo.backend.dto.LessonPlanListQueryDto;
import com.ellifo.backend.dto.LessonPlanRequestDto;
import com.ellifo.backend.dto.ValidationGroups;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.service.LessonPlanManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/lesson-plans")
@RequiredArgsConstructor
public class LessonPlanController {
  private final LessonPlanManagementService service;

  @GetMapping("/coverage-summary")
  @RequiresAnyPermission({
    "VIEW_LESSON_PLAN",
    "ADD_LESSON_PLAN",
    "EDIT_LESSON_PLAN",
    "DELETE_LESSON_PLAN"
  })
  public ApiResponseDto<?> coverageSummary(@jakarta.validation.Valid @ModelAttribute LessonPlanCoverageQueryDto q) {
    return service.coverageSummary(q);
  }

  @PostMapping("/attachments")
  @RequiresAnyPermission({"ADD_LESSON_PLAN"})
  public ApiResponseDto<?> upload(@RequestPart("file") MultipartFile file) {
    return service.upload(file);
  }

  @GetMapping
  @RequiresAnyPermission({
    "VIEW_LESSON_PLAN",
    "ADD_LESSON_PLAN",
    "EDIT_LESSON_PLAN",
    "DELETE_LESSON_PLAN"
  })
  public ApiResponseDto<?> list(@Valid @ModelAttribute LessonPlanListQueryDto q) {
    return service.list(q);
  }

  @PostMapping
  @RequiresAnyPermission({"ADD_LESSON_PLAN"})
  public ApiResponseDto<?> create(
      @org.springframework.validation.annotation.Validated(ValidationGroups.Create.class)
      @RequestBody LessonPlanRequestDto b) {
    return service.create(b);
  }

  @GetMapping("/{id}")
  @RequiresAnyPermission({
    "VIEW_LESSON_PLAN",
    "ADD_LESSON_PLAN",
    "EDIT_LESSON_PLAN",
    "DELETE_LESSON_PLAN"
  })
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresAnyPermission({"EDIT_LESSON_PLAN", "ADD_LESSON_PLAN"})
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody LessonPlanRequestDto b) {
    return service.update(id, b);
  }

  @DeleteMapping("/{id}")
  @RequiresAnyPermission({"DELETE_LESSON_PLAN"})
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/{id}/publish")
  @RequiresAnyPermission({"PUBLISH_LESSON_PLAN", "EDIT_LESSON_PLAN", "ADD_LESSON_PLAN"})
  public ApiResponseDto<?> publish(@PathVariable Integer id) {
    return service.changeStatus(id, "PUBLISHED");
  }

  @PostMapping("/{id}/complete")
  @RequiresAnyPermission({"PUBLISH_LESSON_PLAN", "EDIT_LESSON_PLAN", "ADD_LESSON_PLAN"})
  public ApiResponseDto<?> complete(@PathVariable Integer id) {
    return service.changeStatus(id, "COMPLETED");
  }

  @PostMapping("/{id}/items/{itemId}/coverage")
  @RequiresAnyPermission({"RECORD_LESSON_PLAN_COVERAGE", "EDIT_LESSON_PLAN", "ADD_LESSON_PLAN"})
  public ApiResponseDto<?> coverage(
      @PathVariable Integer id, @PathVariable Integer itemId,
      @jakarta.validation.Valid @RequestBody LessonPlanRequestDto.LessonPlanCoverageRequestDto b) {
    return service.coverage(id, itemId, b);
  }

  @GetMapping("/{id}/attachments/{attachmentId}/file")
  @RequiresAnyPermission({
    "VIEW_LESSON_PLAN",
    "ADD_LESSON_PLAN",
    "EDIT_LESSON_PLAN",
    "DELETE_LESSON_PLAN"
  })
  public ResponseEntity<Resource> file(
      @PathVariable Integer id, @PathVariable Integer attachmentId) {
    return service.file(id, attachmentId);
  }
}
