package com.ellifo.backend.controller;

import com.ellifo.backend.dto.AttendanceBulkMarkDto;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AttendanceRangeFilterDto;
import com.ellifo.backend.dto.SubjectAttendanceDeleteFilterDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AttendanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/subject-attendance")
public class SubjectAttendanceController {
    private final AttendanceService attendanceService;

    @PostMapping("/bulk-mark")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> bulkMark(@RequestBody AttendanceBulkMarkDto request) {
        return attendanceService.bulkMarkSubject(request);
    }

    @PostMapping("/getAttendanceByClassSubjectAndDate")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> byClassSubjectAndDate(@RequestBody AttendanceRangeFilterDto filter) {
        return attendanceService.subjectAttendance(filter);
    }

    @PostMapping("/delete-by-class-subject-date")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> deleteByClassSubjectDatePost(@RequestBody SubjectAttendanceDeleteFilterDto filter) {
        return attendanceService.deleteSubjectAttendanceByClassSubjectDate(filter);
    }

    @DeleteMapping("/by-class-subject-date")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> deleteByClassSubjectDate(@RequestBody SubjectAttendanceDeleteFilterDto filter) {
        return attendanceService.deleteSubjectAttendanceByClassSubjectDate(filter);
    }

    @PutMapping("/{attendanceId}")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> update(@PathVariable Integer attendanceId,
            @RequestBody Map<String, Object> request) {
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
