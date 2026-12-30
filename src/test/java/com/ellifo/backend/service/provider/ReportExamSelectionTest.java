package com.ellifo.backend.service.provider;

import static org.assertj.core.api.Assertions.*;
import com.ellifo.backend.entity.Exam;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ReportExamSelectionTest {
  @Test void emptyFlatIdsDoNotDiscardGroupedExams() {
    assertThat(ReportExamSelection.ids(Map.of("examIds", List.of(), "exams", Map.of("pt1", List.of(4, 5)))))
        .containsExactly(4, 5);
  }
  @Test void missingSelectionsCannotGenerateAnEmptyReport() {
    assertThatThrownBy(() -> ReportExamSelection.ids(Map.of("exams", Map.of())))
        .isInstanceOf(ResponseStatusException.class).hasMessageContaining("Select at least one exam");
  }
  @Test void unavailableAndWrongClassExamsAreRejected() {
    assertThatThrownBy(() -> ReportExamSelection.validate(List.of(4), List.of(), 15, List.of()))
        .hasMessageContaining("unavailable in the current academic year");
    Exam exam = new Exam(); exam.setId(4); exam.setStandardId(99);
    assertThatThrownBy(() -> ReportExamSelection.validate(List.of(4), List.of(exam), 15, List.of()))
        .hasMessageContaining("do not belong to this class");
  }
  @Test void missingStudentMarksCannotGenerateAnEmptyTable() {
    Exam exam = new Exam(); exam.setId(4); exam.setStandardId(15);
    assertThatThrownBy(() -> ReportExamSelection.validate(List.of(4), List.of(exam), 15, List.of()))
        .hasMessageContaining("No marks have been recorded");
  }
}
