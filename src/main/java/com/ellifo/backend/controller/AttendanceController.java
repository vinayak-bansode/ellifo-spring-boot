package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AttendanceUpdateRequestDto;
import com.ellifo.backend.dto.AttendanceClassReportQueryDto;
import com.ellifo.backend.dto.AttendanceBulkMarkDto;
import com.ellifo.backend.dto.AttendanceDeleteFilterDto;
import com.ellifo.backend.dto.AttendanceRangeFilterDto;
import com.ellifo.backend.dto.MonthlyAttendanceMatrixFilterDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AttendanceService;
import com.ellifo.backend.service.CurrentUserService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/attendance")
public class AttendanceController {
  private final AttendanceService attendanceService;
  private final CurrentUserService currentUserService;

  @GetMapping("/monthly-matrix")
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

  @PostMapping("/getAttendanceByClassIdandDate")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> classAttendance(@jakarta.validation.Valid @RequestBody AttendanceRangeFilterDto filter) {
    if (filter.academicYearId() == null)
      filter = new AttendanceRangeFilterDto(
          filter.standardId(), filter.subjectId(), filter.startDate(), filter.endDate(),
          currentUserService.academicYearId(), filter.slot());
    return attendanceService.classAttendance(filter);
  }

  @PostMapping("/bulk-mark")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> bulkMark(@jakarta.validation.Valid @RequestBody AttendanceBulkMarkDto request) {
    return attendanceService.bulkMark(request);
  }

  @DeleteMapping("/by-class-and-date")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> deleteByClassAndDate(
      @jakarta.validation.Valid @RequestBody AttendanceDeleteFilterDto filter) {
    return attendanceService.deleteAttendanceByClassDate(filter);
  }

  @PostMapping("/delete-by-class-date")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> deleteByClassAndDatePost(
      @jakarta.validation.Valid @RequestBody AttendanceDeleteFilterDto filter) {
    return attendanceService.deleteAttendanceByClassDate(filter);
  }

  @PutMapping("/{attendanceId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> update(
      @PathVariable Integer attendanceId, @jakarta.validation.Valid @RequestBody AttendanceUpdateRequestDto request) {
    return attendanceService.updateAttendance(attendanceId, request);
  }

  @DeleteMapping("/{attendanceId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR" })
  public ApiResponseDto<?> delete(@PathVariable Integer attendanceId) {
    return attendanceService.deleteAttendance(attendanceId);
  }

  @GetMapping("/daily-summary")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> dailySummary(@RequestParam(required = false) LocalDate date) {
    return attendanceService.dailySummary(date);
  }

  @GetMapping("/class/{className}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> classAttendance(
      @NotBlank @PathVariable String className, @RequestParam(required = false) LocalDate date) {
    return attendanceService.attendanceByClassName(className, date);
  }

  @GetMapping("/report/class/{className}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> classReport(
      @NotBlank @PathVariable String className,
      @jakarta.validation.Valid @ModelAttribute AttendanceClassReportQueryDto query) {
    return attendanceService.classAttendanceReport(className, query);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<?> studentAttendance(@PathVariable Integer studentId) {
    return attendanceService.attendanceForStudent(studentId);
  }

  @GetMapping("/report/student/{studentId}")
  public ApiResponseDto<?> studentReport(@PathVariable Integer studentId) {
    return attendanceService.attendanceReportForStudent(studentId);
  }

  @GetMapping("/{attendanceId}")
  @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
  public ApiResponseDto<?> get(@PathVariable Integer attendanceId) {
    return attendanceService.getAttendance(attendanceId);
  }
}
