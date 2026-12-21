package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.HomeworkService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/homework")
@RequiredArgsConstructor
public class HomeworkController {
  private final HomeworkService service;

  @PostMapping("/configure-drive")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> configureDrive(@RequestBody Map<String, Object> b) {
    return service.configureDrive(b);
  }

  @GetMapping("/class")
  public ApiResponseDto<?> list(@RequestParam(required = false) Integer standard_id) {
    return service.list(standard_id);
  }

  @PostMapping
  @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_HOMEWORK")
  public ApiResponseDto<?> create(@RequestBody Map<String, Object> b) {
    return service.create(b);
  }

  @PutMapping("/grade")
  @RequiresPermission("GRADE_HOMEWORK")
  public ApiResponseDto<?> grade(@RequestBody Map<String, Object> b) {
    return service.grade(b);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_HOMEWORK")
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.update(id, b);
  }

  @PostMapping("/{id}/send-reminder")
  @RequiresPermission("EDIT_HOMEWORK")
  public ApiResponseDto<?> reminder(@PathVariable Integer id) {
    return service.reminder(id);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_HOMEWORK")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/hand-in")
  public ApiResponseDto<?> handIn(@RequestBody Map<String, Object> b) {
    return service.handIn(Integer.valueOf(String.valueOf(b.get("homework_id"))));
  }

  @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<?> submit(
      @RequestParam("homework_id") Integer id,
      @RequestParam(value = "files", required = false) List<MultipartFile> files) {
    return service.upload(id, files == null ? List.of() : files);
  }

  @GetMapping("/{homework_id}/submissions")
  public ApiResponseDto<?> submissions(Authentication auth, @PathVariable Integer homework_id) {
    if (List.of("STUDENT", "PARENT").contains(service.role()))
      throw new org.springframework.security.access.AccessDeniedException("Not allowed");
    return service.submissions(homework_id);
  }

  @GetMapping("/{homework_id}/my-submission")
  public ApiResponseDto<?> mySubmission(@PathVariable Integer homework_id) {
    return service.mySubmission(homework_id);
  }

  @PatchMapping("/{id}/due-date")
  @RequiresPermission("EDIT_HOMEWORK")
  public ApiResponseDto<?> dueDate(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.dueDate(id, b);
  }

  @GetMapping("/files/{fileId}")
  public ResponseEntity<Resource> file(@PathVariable String fileId) {
    var f = service.file(fileId);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(f.fileName()).build().toString())
        .body(new FileSystemResource(f.path()));
  }
}
