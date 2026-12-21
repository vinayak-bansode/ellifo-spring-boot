package com.ellifo.backend.controller;

import com.ellifo.backend.dto.AttendanceRangeFilterDto;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AttendanceBulkMarkDto;
import com.ellifo.backend.dto.MonthlyAttendanceMatrixFilterDto;
import com.ellifo.backend.dto.AttendanceDeleteFilterDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AttendanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.util.Map;
import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/attendance")
public class AttendanceController {
    private final AttendanceService attendanceService;

    @GetMapping("/monthly-matrix")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> monthlyMatrix(@ModelAttribute MonthlyAttendanceMatrixFilterDto filter) {
        return attendanceService.monthlyMatrix(filter);
    }

    @PostMapping("/getAttendanceByClassIdandDate")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> classAttendance(@RequestBody AttendanceRangeFilterDto filter) {
        return attendanceService.classAttendance(filter);
    }

    @PostMapping("/bulk-mark")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> bulkMark(@RequestBody AttendanceBulkMarkDto request) {
        return attendanceService.bulkMark(request);
    }

    @DeleteMapping("/by-class-and-date")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> deleteByClassAndDate(@RequestBody AttendanceDeleteFilterDto filter) {
        return attendanceService.deleteAttendanceByClassDate(filter);
    }

    @PostMapping("/delete-by-class-date")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> deleteByClassAndDatePost(@RequestBody AttendanceDeleteFilterDto filter) {
        return attendanceService.deleteAttendanceByClassDate(filter);
    }

    @PutMapping("/{attendanceId}")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> update(@PathVariable Integer attendanceId, @RequestBody Map<String, Object> request) {
        return attendanceService.updateAttendance(attendanceId, request);
    }

    @DeleteMapping("/{attendanceId}")
    @RequiresRole({"ADMIN", "CO_ORDINATOR"})
    public ApiResponseDto<?> delete(@PathVariable Integer attendanceId) {
        return attendanceService.deleteAttendance(attendanceId);
    }

    @GetMapping("/daily-summary")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> dailySummary(@RequestParam(required = false) LocalDate date) {
        return attendanceService.dailySummary(date);
    }

    @GetMapping("/class/{className}")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> classAttendance(@PathVariable String className,
            @RequestParam(required = false) LocalDate date) {
        return attendanceService.attendanceByClassName(className, date);
    }

    @GetMapping("/report/class/{className}")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> classReport(@PathVariable String className,
            @RequestParam(required = false) String start_date,
            @RequestParam(required = false) String end_date) {
        return attendanceService.classAttendanceReport(className, start_date, end_date);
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
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    public ApiResponseDto<?> get(@PathVariable Integer attendanceId) {
        return attendanceService.getAttendance(attendanceId);
    }

}
