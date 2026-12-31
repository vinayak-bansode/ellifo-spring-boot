package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.HomeworkRequestDto;
import com.ellifo.backend.dto.HomeworkGradeRequestDto;
import com.ellifo.backend.dto.HomeworkDueDateRequestDto;
import com.ellifo.backend.dto.HomeworkHandInRequestDto;
import com.ellifo.backend.dto.DriveConfigurationRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.HomeworkService;
import com.ellifo.backend.service.CurrentUserService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/homework")
@RequiredArgsConstructor
public class HomeworkController {
  private final HomeworkService service;
  private final CurrentUserService currentUserService;

  @PostMapping("/configure-drive")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> configureDrive(@jakarta.validation.Valid @RequestBody DriveConfigurationRequestDto b) {
    return service.configureDrive(b);
  }

  @GetMapping("/class")
  public ApiResponseDto<?> list(@RequestParam(required = false) Integer standard_id) {
    return service.list(standard_id);
  }

  @PostMapping({"", "/", "/create"})
  @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission(value = "ADD_HOMEWORK", allowScoped = true)
  public ApiResponseDto<?> create(@org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody HomeworkRequestDto b) {
    if (b.getAcademicYearId() == null) b.setAcademicYearId(currentUserService.academicYearId());
    if (b.getAcademicYearId() == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current academic year is not configured");
    return service.create(b);
  }

  @PutMapping("/grade")
  @RequiresPermission(value = "GRADE_HOMEWORK", allowScoped = true)
  public ApiResponseDto<?> grade(@jakarta.validation.Valid @RequestBody HomeworkGradeRequestDto b) {
    return service.grade(b);
  }

  @PutMapping("/{id}")
  @RequiresPermission(value = "EDIT_HOMEWORK", allowScoped = true)
  public ApiResponseDto<?> update(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody HomeworkRequestDto b) {
    return service.update(id, b);
  }

  @PostMapping("/{id}/send-reminder")
  @RequiresPermission(value = "EDIT_HOMEWORK", allowScoped = true)
  public ApiResponseDto<?> reminder(@PathVariable Integer id) {
    return service.reminder(id);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission(value = "DELETE_HOMEWORK", allowScoped = true)
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PostMapping("/hand-in")
  @RequiresPermission("SUBMIT_HOMEWORK")
  public ApiResponseDto<?> handIn(@jakarta.validation.Valid @RequestBody HomeworkHandInRequestDto b) {
    return service.handIn(b.getHomeworkId());
  }

  @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("SUBMIT_HOMEWORK")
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
  @RequiresPermission(value = "EDIT_HOMEWORK", allowScoped = true)
  public ApiResponseDto<?> dueDate(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody HomeworkDueDateRequestDto b) {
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
