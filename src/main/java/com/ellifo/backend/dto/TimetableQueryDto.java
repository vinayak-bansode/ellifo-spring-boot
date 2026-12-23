package com.ellifo.backend.dto;

import org.springframework.web.bind.annotation.RequestParam;

public record TimetableQueryDto(
        @RequestParam(name = "academic_year_id", required = false) Integer academicYearId,
        @RequestParam(required = false) String date,
        @RequestParam(required = false) String kind,
        @RequestParam(name = "from", required = false) String from,
        @RequestParam(name = "to", required = false) String to,
        @RequestParam(name = "include_cancelled", required = false) Boolean includeCancelled,
        @RequestParam(name = "teacher_ids", required = false) String teacherIds,
        @RequestParam(name = "standard_ids", required = false) String standardIds) {
}
