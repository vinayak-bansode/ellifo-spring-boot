package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AttendanceService;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StandardService;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/attendance")
public class AttendanceController {
  private final AttendanceService attendanceService;
  private final CurrentUserService currentUserService;

  @GetMapping(value = "/monthly-matrix", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> monthlyMatrix(
      @jakarta.validation.Valid @ModelAttribute MonthlyAttendanceMatrixFilterDto filter) {
    Integer academicYearId = currentUserService.academicYearId();
    if (academicYearId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A current academic year must be configured");
    }
    return attendanceService.monthlyMatrix(filter, academicYearId);
  }

  @PostMapping(value = "/getAttendanceByClassIdandDate", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> classAttendance(@jakarta.validation.Valid @RequestBody AttendanceRangeFilterDto filter) {
    if (filter.academicYearId() == null)
      filter = new AttendanceRangeFilterDto(
          filter.standardId(), filter.subjectId(), filter.startDate(), filter.endDate(),
          currentUserService.academicYearId(), filter.slot());
    return attendanceService.classAttendance(filter);
  }

  @PostMapping(value = "/bulk-mark", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> bulkMark(@jakarta.validation.Valid @RequestBody AttendanceBulkMarkDto request) {
    return attendanceService.bulkMark(request);
  }

  @DeleteMapping(value = "/by-class-and-date", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> deleteByClassAndDate(
      @jakarta.validation.Valid @RequestBody AttendanceDeleteFilterDto filter) {
    return attendanceService.deleteAttendanceByClassDate(filter);
  }

  @PostMapping(value = "/delete-by-class-date", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> deleteByClassAndDatePost(
      @jakarta.validation.Valid @RequestBody AttendanceDeleteFilterDto filter) {
    return attendanceService.deleteAttendanceByClassDate(filter);
  }

  @PutMapping(value = "/{attendanceId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> update(
      @PathVariable Integer attendanceId, @jakarta.validation.Valid @RequestBody AttendanceUpdateRequestDto request) {
    return attendanceService.updateAttendance(attendanceId, request);
  }

  @DeleteMapping(value = "/{attendanceId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR" })
  public ApiResponseDto<?> delete(@PathVariable Integer attendanceId) {
    return attendanceService.deleteAttendance(attendanceId);
  }

  @GetMapping(value = "/daily-summary", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> dailySummary(@RequestParam(required = false) LocalDate date) {
    return attendanceService.dailySummary(date);
  }

  @GetMapping(value = "/lookup-by-name/{className}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> classAttendance(
      @NotBlank @PathVariable String className, @RequestParam(required = false) LocalDate date) {
    return attendanceService.attendanceByClassName(className, date);
  }

  @GetMapping(value = "/report/class/{className}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> classReport(
      @NotBlank @PathVariable String className,
      @jakarta.validation.Valid @ModelAttribute AttendanceClassReportQueryDto query) {
    return attendanceService.classAttendanceReport(className, query);
  }

  @GetMapping(value = "/student/{studentId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<?> studentAttendance(@PathVariable Integer studentId) {
    return attendanceService.attendanceForStudent(studentId);
  }

  @GetMapping(value = "/report/student/{studentId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<?> studentReport(@PathVariable Integer studentId) {
    return attendanceService.attendanceReportForStudent(studentId);
  }

  @GetMapping(value = "/id/{attendanceId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> get(@PathVariable Integer attendanceId) {
    return attendanceService.getAttendance(attendanceId);
  }
}
