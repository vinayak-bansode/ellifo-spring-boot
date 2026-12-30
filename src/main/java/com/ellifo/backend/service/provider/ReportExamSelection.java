package com.ellifo.backend.service.provider;

import com.ellifo.backend.entity.Exam;
import com.ellifo.backend.entity.ExamResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Resolves saved exam groups and prevents reports with empty marks tables. */
final class ReportExamSelection {
  private ReportExamSelection() {}

  static List<Integer> ids(Map<String, Object> config) {
    List<Integer> ids = extract(config.get("examIds"));
    if (ids.isEmpty()) ids = extract(config.get("exams"));
    if (ids.isEmpty())
      throw invalid("Select at least one exam in the report card configuration before generating the PDF.");
    return ids;
  }

  static void validate(List<Integer> ids, List<Exam> exams, Integer standardId,
      List<ExamResult> results) {
    if (!exams.stream().map(Exam::getId).toList().containsAll(ids))
      throw invalid("One or more selected exams are unavailable in the current academic year. Update the report card configuration.");
    if (standardId != null && exams.stream().anyMatch(exam -> !Objects.equals(standardId, exam.getStandardId())))
      throw invalid("The selected exams do not belong to this class. Update the report card configuration.");
    if (results.isEmpty())
      throw invalid("No marks have been recorded for this student in the selected exams. Enter exam results before generating the report card.");
  }

  private static List<Integer> extract(Object value) {
    List<Integer> ids = new ArrayList<>();
    if (value instanceof Map<?, ?> map) {
      if (map.get("id") != null) ids.addAll(extract(map.get("id")));
      else map.values().forEach(item -> ids.addAll(extract(item)));
    } else if (value instanceof Iterable<?> items) {
      items.forEach(item -> ids.addAll(extract(item)));
    } else if (value != null) {
      try {
        int id = Integer.parseInt(value.toString());
        if (id > 0) ids.add(id);
      } catch (NumberFormatException ignored) { }
    }
    return ids.stream().distinct().toList();
  }

  private static ResponseStatusException invalid(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }
}
