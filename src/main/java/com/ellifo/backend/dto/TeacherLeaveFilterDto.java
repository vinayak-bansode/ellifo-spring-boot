package com.ellifo.backend.dto;

import org.springframework.web.bind.annotation.BindParam;

public record TeacherLeaveFilterDto(
        String status,
        @BindParam("teacher_id") String teacherId,
        String search,
        String page,
        String limit,
        @BindParam("academic_year_id") String academicYearId,
        @BindParam("start_date") String startDate,
        @BindParam("end_date") String endDate,
        String sortBy,
        String sortOrder) {
}
