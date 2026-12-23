package com.ellifo.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record AcademicPlannerResponseDto(
        Integer id,
        Integer organization_id,
        Integer academic_year_id,
        Integer created_by,
        String type,
        String title,
        String body,
        Instant start_date,
        Instant end_date,
        String location,
        String priority,
        String status,
        List<Map<String, Object>> attachments,
        boolean is_recurring,
        Map<String, Object> recurrence_rule,
        List<Integer> target_audience,
        String color_code,
        Instant created_at,
        Instant updated_at,
        String creator_name,
        String creator_avatar) {
}
