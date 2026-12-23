package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SubjectAttendanceUpdateRequestDto;
import com.ellifo.backend.dto.AttendanceBulkMarkDto;
import com.ellifo.backend.dto.SubjectAttendanceRangeFilterDto;
import com.ellifo.backend.dto.SubjectAttendanceDeleteFilterDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AttendanceService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/subject-attendance")
public class SubjectAttendanceController {
  private final AttendanceService attendanceService;
  private final CurrentUserService currentUserService;

  @PostMapping("/bulk-mark")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> bulkMark(@jakarta.validation.Valid @RequestBody AttendanceBulkMarkDto request) {
    return attendanceService.bulkMarkSubject(request);
  }

  @PostMapping("/getAttendanceByClassSubjectAndDate")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> byClassSubjectAndDate(@jakarta.validation.Valid @RequestBody SubjectAttendanceRangeFilterDto filter) {
    if (filter.academicYearId() == null) filter = new SubjectAttendanceRangeFilterDto(
        filter.standardId(), filter.subjectId(), filter.startDate(), filter.endDate(),
        currentUserService.academicYearId(), filter.slot());
    return attendanceService.subjectAttendance(filter);
  }

  @PostMapping("/delete-by-class-subject-date")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> deleteByClassSubjectDatePost(
      @jakarta.validation.Valid @RequestBody SubjectAttendanceDeleteFilterDto filter) {
    return attendanceService.deleteSubjectAttendanceByClassSubjectDate(filter);
  }

  @DeleteMapping("/by-class-subject-date")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> deleteByClassSubjectDate(
      @jakarta.validation.Valid @RequestBody SubjectAttendanceDeleteFilterDto filter) {
    return attendanceService.deleteSubjectAttendanceByClassSubjectDate(filter);
  }

  @PutMapping("/{attendanceId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> update(
      @PathVariable Integer attendanceId,
      @jakarta.validation.Valid @RequestBody SubjectAttendanceUpdateRequestDto request) {
    return attendanceService.updateSubjectAttendance(attendanceId, request);
  }

  @DeleteMapping("/{attendanceId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR" })
  public ApiResponseDto<?> delete(@PathVariable Integer attendanceId) {
    return attendanceService.deleteSubjectAttendance(attendanceId);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<?> student(@PathVariable Integer studentId) {
    return attendanceService.subjectAttendanceForStudent(studentId);
  }

  @GetMapping("/{attendanceId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> get(@PathVariable Integer attendanceId) {
    return attendanceService.getSubjectAttendance(attendanceId);
  }
}
