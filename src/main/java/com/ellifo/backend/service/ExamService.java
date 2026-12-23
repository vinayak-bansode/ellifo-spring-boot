package com.ellifo.backend.service;

import static com.ellifo.backend.exception.ApiErrors.*;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.constants.ExamResultStatus;
import com.ellifo.backend.constants.ExamStatus;
import com.ellifo.backend.constants.ExamType;
import com.ellifo.backend.dto.ExamRequestDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ExamService {
  private final ExamRepository exams;
  private final ExamResultRepository results;
  private final CurrentUserService current;
  private final AcademicYearRepository years;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;

  private Integer currentOrganizationId() {
    return current.organizationId();
  }


  private Exam requireExam(Integer id) {
    return exams
        .findByIdAndOrganizationId(id, currentOrganizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam not found"));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Integer year, Integer standard, Integer subject) {
    Integer o = currentOrganizationId();
    if (year == null) return ApiResponseDto.success(List.of());
    final Integer y = year;
    Set<Integer> allowed = familyStandards(y);
    if (allowed != null && allowed.isEmpty()) return ApiResponseDto.success(List.of());
    var rows = exams.findFilteredForYear(
            o, y, standard, subject, allowed != null,
            allowed == null ? List.of(-1) : List.copyOf(allowed))
        .stream().map(this::toExamResponse).toList();
    return ApiResponseDto.success(rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    Exam e = requireExam(id);
    Set<Integer> allowed = familyStandards(e.getAcademicYearId());
    if (allowed != null && ("DRAFT".equals(e.getStatus()) || !allowed.contains(e.getStandardId())))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam not found");
    return ApiResponseDto.success("Exam retrieved successfully", toExamResponse(e));
  }

  @Transactional
  public ApiResponseDto<?> create(ExamRequestDto b) {
    Integer o = currentOrganizationId();
    Integer year = b.academic_year_id();
    Integer standard = b.standard_id(), subject = b.subject_id();
    String title = b.title();
    ExamType examType = b.exam_type();
    BigDecimal max = b.max_marks();
    Exam e = new Exam();
    e.setOrganizationId(o);
    e.setAcademicYearId(year);
    e.setStandardId(standard);
    e.setSubjectId(subject);
    e.setTitle(title);
    e.setExamCode(java.util.Objects.toString(b.exam_code(), null));
    e.setExamType(examType);
    e.setDescription(java.util.Objects.toString(b.description(), null));
    e.setMaxMarks(max);
    e.setStartDate(b.start_date());
    e.setEndDate(b.end_date());
    e.setResultPublishDate(b.result_publish_date());
    e.setStatus(b.status() == null ? ExamStatus.ACTIVE : b.status());
    e.setResultStatus(ExamResultStatus.DRAFT);
    e.setCreatedBy(current.userId());
    return ApiResponseDto.success("Exam created successfully", toExamResponse(exams.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, ExamRequestDto b) {
    Exam e = requireExam(id);
    if (b.title() != null) e.setTitle(java.util.Objects.toString(b.title(), null));
    if (b.description() != null) e.setDescription(java.util.Objects.toString(b.description(), null));
    if (b.exam_type() != null) e.setExamType(b.exam_type());
    if (b.max_marks() != null) {
      BigDecimal next = b.max_marks();
      e.setMaxMarks(next);
      List<ExamResult> examResults = results.findAllByExamId(e.getId());
      for (ExamResult r : examResults) {
        r.setMaxMarks(next);
        r.setPercentage(
            r.getMarks()
                .multiply(new BigDecimal("100"))
                .divide(next, 2, java.math.RoundingMode.HALF_UP));
      }
      results.saveAll(examResults);
    }
    if (b.start_date() != null) e.setStartDate(b.start_date());
    if (b.end_date() != null) e.setEndDate(b.end_date());
    if (b.result_publish_date() != null) e.setResultPublishDate(b.result_publish_date());
    if (b.status() != null) e.setStatus(b.status());
    return ApiResponseDto.success("Exam updated successfully", toExamResponse(exams.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Exam e = requireExam(id);
    results.deleteAllByExamId(id);
    exams.delete(e);
    return ApiResponseDto.success("Exam deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<?> publish(Integer id) {
    Exam e = requireExam(id);
    e.setStatus(ExamStatus.PUBLISHED);
    e.setResultStatus(ExamResultStatus.PUBLISHED);
    e.setResultPublishDate(LocalDate.now());
    return ApiResponseDto.success("Exam results published successfully", toExamResponse(exams.save(e)));
  }

  private Set<Integer> familyStandards(Integer year) {
    String role = current.role();
    if (!List.of("STUDENT", "PARENT").contains(role)) return null;
    return new HashSet<>(current.accessibleStandardIds());
  }

  private Map<String, Object> toExamResponse(Exam e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("organization_id", e.getOrganizationId());
    m.put("academic_year_id", e.getAcademicYearId());
    m.put("standard_id", e.getStandardId());
    m.put("subject_id", e.getSubjectId());
    m.put(
        "standard_name",
        standards
            .findByIdAndOrganization_Id(e.getStandardId(), currentOrganizationId())
            .map(x -> x.getClassName())
            .orElse(null));
    m.put(
        "subject_name",
        subjects
            .findByIdAndOrganization_Id(e.getSubjectId(), currentOrganizationId())
            .map(x -> x.getName())
            .orElse(null));
    m.put("title", e.getTitle());
    m.put("exam_code", e.getExamCode());
    m.put("exam_type", e.getExamType());
    m.put("description", e.getDescription());
    m.put("max_marks", e.getMaxMarks());
    m.put("start_date", e.getStartDate());
    m.put("end_date", e.getEndDate());
    m.put("result_publish_date", e.getResultPublishDate());
    m.put("status", e.getStatus());
    m.put("result_status", e.getResultStatus());
    m.put("created_at", e.getCreatedAt());
    m.put("updated_at", e.getUpdatedAt());
    return m;
  }


  private boolean same(String a, String b) {
    return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
  }

  private boolean samePhone(String a, String b) {
    if (a == null || b == null) return false;
    String x = a.replaceAll("\\D", ""), y = b.replaceAll("\\D", "");
    return x.length() > 9
        && y.length() > 9
        && x.substring(x.length() - 10).equals(y.substring(y.length() - 10));
  }
}
