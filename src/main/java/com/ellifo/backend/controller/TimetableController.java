package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TimetableQueryDto;
import com.ellifo.backend.dto.TimetableEntryRequestDto;
import com.ellifo.backend.dto.TimetableBulkRequestDto;
import com.ellifo.backend.dto.TimetableCopyWeekRequestDto;
import com.ellifo.backend.dto.TimetableCopyWeekResponseDto;
import com.ellifo.backend.dto.TimetableResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.TimetableService;
import com.ellifo.backend.service.CurrentUserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Validated
@RequestMapping("/timetables")
@RequiredArgsConstructor
public class TimetableController {
  private final TimetableService service;
  private final CurrentUserService currentUserService;

  @GetMapping("/standard/{standardId}")
  public ApiResponseDto<List<TimetableResponseDto>> byStandard(
      @NotEmpty @PathVariable List<Integer> standardId, @jakarta.validation.Valid @ModelAttribute TimetableQueryDto query) {
    query = withAcademicYear(query);
    return service.byStandard(standardId, query);
  }

  @GetMapping("/teacher/{teacherId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<List<TimetableResponseDto>> byTeacher(
      @NotEmpty @PathVariable List<Integer> teacherId, @jakarta.validation.Valid @ModelAttribute TimetableQueryDto query) {
    query = withAcademicYear(query);
    return service.byTeacher(teacherId, query);
  }

  @GetMapping("/teacher-self")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<List<TimetableResponseDto>> self(@jakarta.validation.Valid @ModelAttribute TimetableQueryDto query) {
    query = withAcademicYear(query);
    return service.byTeacher(List.of(service.currentTeacherId()), query);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<List<TimetableResponseDto>> byStudent(
      @PathVariable Integer studentId, @RequestParam(required = false) String date) {
    return service.byStudent(studentId, date);
  }

  private TimetableQueryDto withAcademicYear(TimetableQueryDto query) {
    if (query.academicYearId() != null) return query;
    return new TimetableQueryDto(currentUserService.academicYearId(), query.date(), query.kind(),
        query.from(), query.to(), query.includeCancelled(), query.teacherIds(), query.standardIds());
  }

  @PostMapping("/upsert")
  @RequiresAnyPermission(value = { "ADD_TIMETABLE", "EDIT_TIMETABLE" }, allowScoped = true)
  public ApiResponseDto<TimetableResponseDto> upsert(@jakarta.validation.Valid @RequestBody TimetableEntryRequestDto body) {
    if (body.getStandardId() == null && body.getId() == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "standard_id is required");
    if (body.getAcademicYearId() == null) body.setAcademicYearId(currentUserService.academicYearId());
    return service.upsert(body);
  }

  @PostMapping("/bulk-upsert")
  @RequiresAnyPermission(value = { "ADD_TIMETABLE", "EDIT_TIMETABLE" }, allowScoped = true)
  public ApiResponseDto<List<TimetableResponseDto>> bulk(@jakarta.validation.Valid @RequestBody TimetableBulkRequestDto body) {
    if (body.getAcademicYearId() == null) body.setAcademicYearId(currentUserService.academicYearId());
    return service.bulk(body);
  }

  @PostMapping("/copy-week")
  @RequiresPermission(value = "ADD_TIMETABLE", allowScoped = true)
  public ApiResponseDto<TimetableCopyWeekResponseDto> copyWeek(@jakarta.validation.Valid @RequestBody TimetableCopyWeekRequestDto body) {
    return service.copyWeek(body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission(value = "DELETE_TIMETABLE", allowScoped = true)
  public ApiResponseDto<IdResponseDto> delete(@PathVariable Integer id) {
    return service.delete(id);
  }
}
