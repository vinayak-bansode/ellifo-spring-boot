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
import java.time.LocalDate;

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
  public ApiResponseDto<?> coverageSummary(@RequestParam(name = "mapping_id") Integer mappingId) {
    LessonPlanCoverageQueryDto q = new LessonPlanCoverageQueryDto();
    q.setMappingId(mappingId);
    return service.coverageSummary(q);
  }

  @PostMapping("/attachments")
  @RequiresAnyPermission({"ADD_LESSON_PLAN"})
  public ApiResponseDto<?> upload(@RequestPart("file") MultipartFile file) {
    return service.upload(file);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @RequiresAnyPermission({
    "VIEW_LESSON_PLAN",
    "ADD_LESSON_PLAN",
    "EDIT_LESSON_PLAN",
    "DELETE_LESSON_PLAN"
  })
  public ApiResponseDto<?> list(
      @RequestParam(name = "academic_year_id", required = false) Integer academicYearId,
      @RequestParam(name = "standard_id", required = false) Integer standardId,
      @RequestParam(name = "subject_id", required = false) Integer subjectId,
      @RequestParam(name = "teacher_id", required = false) Integer teacherId,
      @RequestParam(name = "timetable_id", required = false) Integer timetableId,
      @RequestParam(required = false) String status,
      @RequestParam(name = "start_date", required = false) LocalDate startDate,
      @RequestParam(name = "end_date", required = false) LocalDate endDate,
      @RequestParam(required = false) String search,
      @RequestParam(defaultValue = "1") Integer page,
      @RequestParam(defaultValue = "20") Integer limit) {
    LessonPlanListQueryDto q = new LessonPlanListQueryDto();
    q.setAcademicYearId(academicYearId);
    q.setStandardId(standardId);
    q.setSubjectId(subjectId);
    q.setTeacherId(teacherId);
    q.setTimetableId(timetableId);
    q.setStatus(status);
    q.setStartDate(startDate);
    q.setEndDate(endDate);
    q.setSearch(search);
    q.setPage(page);
    q.setLimit(limit);
    return service.list(q);
  }

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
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
