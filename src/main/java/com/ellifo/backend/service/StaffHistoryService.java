package com.ellifo.backend.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Counts the school records that make deleting a staff account unsafe. */
@Service
@RequiredArgsConstructor
public class StaffHistoryService {
  private final JdbcTemplate jdbc;

  public List<Map<String, Object>> blockers(Integer userId) {
    List<Map<String, Object>> result = new ArrayList<>();
    add(result, "class/subject assignments",
        "select count(*) from teacher_standard_subjects where user_id = ?", userId);
    add(result, "timetable periods", "select count(*) from timetables where user_id = ?", userId);
    add(result, "homework", "select count(*) from homeworks where teacher_id = ?", userId);
    add(result, "online tests", "select count(*) from online_tests where teacher_id = ?", userId);
    add(result, "exams", "select count(*) from exams where created_by = ?", userId);
    add(result, "exam results entered", "select count(*) from exam_results where created_by = ?", userId);
    add(result, "leave records", "select count(*) from teacher_leaves where teacher_id = ?", userId);
    add(result, "study materials", "select count(*) from study_materials where created_by = ?", userId);
    add(result, "attendance marked", "select count(*) from attendance where marked_by = cast(? as char)", userId);
    add(result, "subject attendance marked",
        "select count(*) from subject_attendance where marked_by = cast(? as char)", userId);
    return result;
  }

  private void add(List<Map<String, Object>> out, String label, String sql, Integer userId) {
    Integer count = jdbc.queryForObject(sql, Integer.class, userId);
    if (count != null && count > 0) {
      Map<String, Object> blocker = new LinkedHashMap<>();
      blocker.put("label", label);
      blocker.put("count", count);
      out.add(blocker);
    }
  }
}
