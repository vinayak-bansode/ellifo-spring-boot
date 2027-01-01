package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.BulkExamResultsRequestDto;
import com.ellifo.backend.dto.ExamResultRequestDto;
import com.ellifo.backend.constants.ExamResultGrade;
import com.ellifo.backend.entity.Exam;
import com.ellifo.backend.entity.ExamResult;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.repository.ExamRepository;
import com.ellifo.backend.repository.ExamResultRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ExamResultService {
  private final ExamResultRepository results;
  private final ExamRepository exams;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final CurrentUserService current;
  private final StandardService standardService;
  private final com.ellifo.backend.security.PermissionEvaluator permissionEvaluator;

  private void requireScope(String action, Exam exam, Integer owner) {
    if ("ADMIN".equalsIgnoreCase(current.role())) return;
    var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
    String scope = permissionEvaluator.classSubjectScope(auth, action, "EXAM_RESULT");
    if (scope == null || ("OWN".equals(scope) && !java.util.Objects.equals(owner, current.userId()))
        || !standardService.listForUser(current.userId()).data().stream().anyMatch(c -> c.id().equals(exam.getStandardId())))
      throw new org.springframework.security.access.AccessDeniedException("Exam result is outside your access scope");
  }

  private Integer organizationId() {
    return current.organizationId();
  }

  private Exam findExam(Integer id) {
    return exams
        .findByIdAndOrganizationId(id, organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam not found"));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> byExam(Integer id) {
    findExam(id);
    return ApiResponseDto.success(toExamResultResponses(results.findAllByExamId(id)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> byStudent(Integer id) {
    students
        .findByIdAndOrganization_Id(id, organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    var examIds =
        exams.findAllByOrganizationId(organizationId()).stream().map(Exam::getId).toList();
    var data = results.findAllByExamIdIn(examIds).stream()
        .filter(result -> result.getStudentId().equals(id)).toList();
    return ApiResponseDto.success(toExamResultResponses(data));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> all() {
    var examIds =
        exams.findAllByOrganizationId(organizationId()).stream().map(Exam::getId).toList();
    return ApiResponseDto.success(toExamResultResponses(results.findAllByExamIdIn(examIds)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> byId(Integer id) {
    ExamResult result =
        results
            .findById(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam result not found"));
    findExam(result.getExamId());
    return ApiResponseDto.success(toExamResultResponse(result));
  }

  @Transactional
  public ApiResponseDto<?> create(ExamResultRequestDto dto) {
    return ApiResponseDto.success(saveExamResult(dto, null));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, ExamResultRequestDto dto) {
    ExamResult old =
        results
            .findById(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam result not found"));
    findExam(old.getExamId());
    return ApiResponseDto.success(saveExamResult(dto, old));
  }

  private Map<String, Object> saveExamResult(ExamResultRequestDto dto, ExamResult result) {
    Exam exam = findExam(dto.exam_id());
    requireScope(result == null ? "ADD" : "EDIT", exam, result == null ? current.userId() : result.getCreatedBy());
    Student student =
        students
            .findByIdAndOrganization_Id(dto.student_id(), organizationId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    assertStudentInExamClass(student, exam);
    ExamResult target = result == null ? findStudentExamResult(exam, student) : result;
    MarksEntry marksEntry = validatedMarks(dto, exam);
    updateExamResult(target, dto, exam, student, marksEntry);
    ExamResult saved = results.save(target);
    recalculate(exam);
    return toExamResultResponse(saved);
  }

  /** Confirms the student belongs to the class and academic year attached to the exam. */
  private void assertStudentInExamClass(Student student, Exam exam) {
    boolean enrolled = enrollments
        .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
            student.getId(), organizationId(), exam.getAcademicYearId())
        .map(enrollment -> enrollment.getStandard().getId().equals(exam.getStandardId()))
        .orElse(false);
    if (!enrolled) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Student is not enrolled in this exam class");
    }
  }

  /** Finds an existing exam result for this student or creates an empty result object. */
  private ExamResult findStudentExamResult(Exam exam, Student student) {
    return results.findAllByExamId(exam.getId()).stream()
        .filter(existing -> existing.getStudentId().equals(student.getId()))
        .findFirst()
        .orElseGet(ExamResult::new);
  }

  /** Validates the maximum and obtained marks before applying the result. */
  private MarksEntry validatedMarks(ExamResultRequestDto dto, Exam exam) {
    BigDecimal maximum = dto.max_marks() == null ? exam.getMaxMarks() : dto.max_marks();
    BigDecimal obtained = Boolean.TRUE.equals(dto.is_absent()) ? BigDecimal.ZERO : dto.marks();
    if (maximum == null || maximum.signum() <= 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Maximum marks must be greater than zero");
    }
    if (obtained == null || obtained.signum() < 0 || obtained.compareTo(maximum) > 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Marks must be between zero and maximum marks");
    }
    return new MarksEntry(maximum, obtained);
  }

  /** Applies validated mark values and derives percentage, grade, and audit fields. */
  private void updateExamResult(
      ExamResult result,
      ExamResultRequestDto dto,
      Exam exam,
      Student student,
      MarksEntry marks) {
    result.setExamId(exam.getId());
    result.setStudentId(student.getId());
    result.setMarks(marks.obtained());
    result.setMaxMarks(marks.maximum());
    result.setAbsent(Boolean.TRUE.equals(dto.is_absent()));
    result.setComment(dto.comment());
    result.setPercentage(result.isAbsent()
        ? BigDecimal.ZERO
        : percentage(marks.obtained(), marks.maximum()));
    result.setGrade(grade(result.getPercentage()));
    result.setUpdatedBy(current.userId());
    if (result.getId() == null) result.setCreatedBy(current.userId());
  }

  private record MarksEntry(BigDecimal maximum, BigDecimal obtained) {}

  @Transactional
  public ApiResponseDto<?> bulk(BulkExamResultsRequestDto request) {
    List<Map<String, Object>> data = new ArrayList<>();
    for (ExamResultRequestDto dto : request.results()) {
      data.add(saveExamResult(dto, null));
    }
    return ApiResponseDto.success("Exam results saved successfully", data);
  }

  @Transactional
  public ApiResponseDto<?> calculate(Integer id) {
    Exam exam = findExam(id);
    requireScope("EDIT", exam, exam.getCreatedBy());
    List<ExamResult> rows = recalculate(exam);
    List<Map<String, Object>> ranked =
        rows.stream()
            .sorted(
                Comparator.comparing(ExamResult::getMarks, Comparator.reverseOrder())
                    .thenComparing(ExamResult::getStudentId))
            .map(
                result -> {
                  Map<String, Object> entry = new LinkedHashMap<>();
                  entry.put("student_id", result.getStudentId());
                  entry.put(
                      "rank",
                      1L
                          + rows.stream()
                              .filter(other -> other.getMarks().compareTo(result.getMarks()) > 0)
                              .count());
                  entry.put("marks", result.getMarks());
                  return entry;
                })
            .toList();

    Map<String, Object> data = new LinkedHashMap<>();
    data.put("exam_id", id);
    data.put("total_results", rows.size());
    data.put("calculated", true);
    data.put("rank_json", ranked);
    return ApiResponseDto.success("Exam results calculated successfully", data);
  }

  private List<ExamResult> recalculate(Exam exam) {
    List<ExamResult> rows = results.findAllByExamId(exam.getId());
    if (rows.isEmpty()) {
      return rows;
    }

    List<BigDecimal> presentScores =
        rows.stream().filter(result -> !result.isAbsent()).map(ExamResult::getMarks).toList();
    for (ExamResult result : rows) {
      BigDecimal maxMarks =
          result.getMaxMarks() == null ? exam.getMaxMarks() : result.getMaxMarks();
      BigDecimal resultPercentage =
          result.isAbsent() ? BigDecimal.ZERO : percentage(result.getMarks(), maxMarks);
      result.setPercentage(resultPercentage);
      result.setGrade(grade(resultPercentage));

      long lowerScores =
          presentScores.stream().filter(score -> score.compareTo(result.getMarks()) < 0).count();
      BigDecimal percentile =
          result.isAbsent() || presentScores.isEmpty()
              ? BigDecimal.ZERO
              : BigDecimal.valueOf(lowerScores * 100.0 / presentScores.size())
                  .setScale(2, RoundingMode.HALF_UP);
      result.setPercentile(percentile);
    }
    return results.saveAll(rows);
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    ExamResult result =
        results
            .findById(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam result not found"));
    requireScope("DELETE", findExam(result.getExamId()), result.getCreatedBy());
    results.delete(result);
    return ApiResponseDto.success("Exam result deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> roster(Integer id) {
    Exam exam = findExam(id);
    requireScope("VIEW", exam, exam.getCreatedBy());
    var data =
        enrollments
            .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                exam.getStandardId(), organizationId(), exam.getAcademicYearId())
            .stream()
            .map(
                enrollment -> {
                  Student student = enrollment.getStudent();
                  Map<String, Object> row = new LinkedHashMap<>();
                  row.put("id", student.getId());
                  row.put("first_name", student.getFirstName());
                  row.put("middle_name", student.getMiddleName());
                  row.put("last_name", student.getLastName());
                  row.put("roll_number", student.getRollNumber());
                  row.put("class_name", enrollment.getStandard().getClassName());
                  row.put("section", enrollment.getStandard().getSection());
                  return row;
                })
            .toList();
    return ApiResponseDto.success(data);
  }

  private Map<String, Object> toExamResultResponse(ExamResult result) {
    return toExamResultResponses(List.of(result)).get(0);
  }

  /** Loads student and exam display data once for a result list. */
  private List<Map<String, Object>> toExamResultResponses(List<ExamResult> rows) {
    if (rows.isEmpty()) return List.of();
    rows = rows.stream().filter(row -> {
      try { requireScope("VIEW", findExam(row.getExamId()), row.getCreatedBy()); return true; }
      catch (org.springframework.security.access.AccessDeniedException denied) { return false; }
    }).toList();
    Integer organizationId = organizationId();
    List<Integer> studentIds = rows.stream().map(ExamResult::getStudentId).distinct().toList();
    List<Integer> examIds = rows.stream().map(ExamResult::getExamId).distinct().toList();
    Map<Integer, Student> studentById = students.findAllByOrganization_IdAndIdIn(
        organizationId, studentIds).stream()
        .collect(java.util.stream.Collectors.toMap(Student::getId, student -> student));
    Map<Integer, Exam> examById = exams.findAllByOrganizationIdAndIdIn(
        organizationId, examIds).stream()
        .collect(java.util.stream.Collectors.toMap(Exam::getId, exam -> exam));
    return rows.stream().map(row -> toExamResultResponse(
        row, studentById.get(row.getStudentId()), examById.get(row.getExamId()))).toList();
  }

  private Map<String, Object> toExamResultResponse(ExamResult result, Student student, Exam exam) {

    Map<String, Object> examData = new LinkedHashMap<>();
    if (exam != null) {
      examData.put("id", exam.getId());
      examData.put("title", exam.getTitle());
      examData.put("exam_type", exam.getExamType());
    }

    Map<String, Object> studentData = new LinkedHashMap<>();
    if (student != null) {
      studentData.put("id", student.getId());
      studentData.put("first_name", student.getFirstName());
      studentData.put("last_name", student.getLastName());
      studentData.put("roll_number", student.getRollNumber());
    }

    Map<String, Object> data = new LinkedHashMap<>();
    data.put("id", result.getId());
    data.put("exam_id", result.getExamId());
    data.put("student_id", result.getStudentId());
    data.put("marks", result.getMarks());
    data.put("max_marks", result.getMaxMarks());
    data.put("percentage", result.getPercentage());
    data.put("percentile", result.getPercentile());
    data.put("grade", result.getGrade());
    data.put("is_absent", result.isAbsent());
    data.put("comment", result.getComment());
    data.put("Student", studentData);
    data.put("Exam", examData);
    return data;
  }

  private BigDecimal percentage(BigDecimal marks, BigDecimal maxMarks) {
    return marks.multiply(new BigDecimal("100")).divide(maxMarks, 2, RoundingMode.HALF_UP);
  }

  private ExamResultGrade grade(BigDecimal percentage) {
    if (percentage.compareTo(new BigDecimal("90")) >= 0) return ExamResultGrade.A;
    if (percentage.compareTo(new BigDecimal("75")) >= 0) return ExamResultGrade.B;
    if (percentage.compareTo(new BigDecimal("60")) >= 0) return ExamResultGrade.C;
    if (percentage.compareTo(new BigDecimal("40")) >= 0) return ExamResultGrade.D;
    return ExamResultGrade.F;
  }
}
