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
  private final StandardService standardService;
  private final com.ellifo.backend.security.PermissionEvaluator permissionEvaluator;
  private final NotificationEventPublisher notificationEvents;

  private void requireScope(String action, Integer standardId, Integer ownerId) {
    if ("ADMIN".equalsIgnoreCase(current.role())) return;
    var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
    String scope = permissionEvaluator.classSubjectScope(auth, action, "EXAM");
    if (scope == null || ("OWN".equals(scope) && !Objects.equals(ownerId, current.userId()))
        || !standardService.listForUser(current.userId()).data().stream().anyMatch(c -> c.id().equals(standardId)))
      throw new org.springframework.security.access.AccessDeniedException("Exam is outside your access scope");
  }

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
    List<Exam> examRows = exams.findFilteredForYear(
            o, y, standard, subject, allowed != null,
            allowed == null ? List.of(-1) : List.copyOf(allowed));
    return ApiResponseDto.success(toExamResponses(examRows, o));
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
    requireScope("ADD", b.standard_id(), current.userId());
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
    Exam saved = exams.save(e);
    if (saved.getStatus() == ExamStatus.ACTIVE || saved.getStatus() == ExamStatus.PUBLISHED)
      notificationEvents.publish(NotificationEvent.of(
          "exam", currentOrganizationId(), current.userId(), saved.getId(),
          saved.getTitle(), java.util.Objects.toString(saved.getDescription(), saved.getTitle()),
          "STANDARD_STUDENTS", List.of(), List.of(saved.getStandardId()), List.of(),
          saved.getAcademicYearId()).withSubject(saved.getSubjectId()));
    return ApiResponseDto.success("Exam created successfully", toExamResponse(saved));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, ExamRequestDto b) {
    Exam e = requireExam(id);
    ExamStatus before = e.getStatus();
    requireScope("EDIT", e.getStandardId(), e.getCreatedBy());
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
    Exam saved = exams.save(e);
    if (before != ExamStatus.ACTIVE && before != ExamStatus.PUBLISHED
        && (saved.getStatus() == ExamStatus.ACTIVE || saved.getStatus() == ExamStatus.PUBLISHED))
      notificationEvents.publish(NotificationEvent.of(
          "exam", currentOrganizationId(), current.userId(), saved.getId(),
          saved.getTitle(), java.util.Objects.toString(saved.getDescription(), saved.getTitle()),
          "STANDARD_STUDENTS", List.of(), List.of(saved.getStandardId()), List.of(),
          saved.getAcademicYearId()).withSubject(saved.getSubjectId()));
    return ApiResponseDto.success("Exam updated successfully", toExamResponse(saved));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Exam e = requireExam(id);
    requireScope("DELETE", e.getStandardId(), e.getCreatedBy());
    results.deleteAllByExamId(id);
    exams.delete(e);
    return ApiResponseDto.success("Exam deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<?> publish(Integer id) {
    Exam e = requireExam(id);
    requireScope("EDIT", e.getStandardId(), e.getCreatedBy());
    boolean publishingResults = e.getResultStatus() != ExamResultStatus.PUBLISHED;
    e.setStatus(ExamStatus.PUBLISHED);
    e.setResultStatus(ExamResultStatus.PUBLISHED);
    e.setResultPublishDate(LocalDate.now());
    Exam saved = exams.save(e);
    if (publishingResults)
      notificationEvents.publish(NotificationEvent.of(
          "exam_result", currentOrganizationId(), current.userId(), saved.getId(),
          "Exam results published: " + saved.getTitle(),
          "Results for " + saved.getTitle() + " are now available. Sign in to view them.",
          "STANDARD_STUDENTS", List.of(), List.of(saved.getStandardId()), List.of(),
          saved.getAcademicYearId()).withSubject(saved.getSubjectId()));
    return ApiResponseDto.success("Exam results published successfully", toExamResponse(saved));
  }

  private Set<Integer> familyStandards(Integer year) {
    String role = current.role();
    if (!List.of("STUDENT", "PARENT").contains(role)) return null;
    return new HashSet<>(current.accessibleStandardIds());
  }

  private Map<String, Object> toExamResponse(Exam e) {
    return toExamResponses(List.of(e), currentOrganizationId()).get(0);
  }

  /** Resolves display names for the entire result page in two scoped queries. */
  private List<Map<String, Object>> toExamResponses(List<Exam> examRows, Integer organizationId) {
    List<Integer> standardIds = examRows.stream().map(Exam::getStandardId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> subjectIds = examRows.stream().map(Exam::getSubjectId)
        .filter(Objects::nonNull).distinct().toList();
    Map<Integer, String> standardNames = standardIds.isEmpty() ? Map.of()
        : standards.findAllByOrganization_IdAndIdIn(organizationId, standardIds).stream()
            .collect(java.util.stream.Collectors.toMap(Standard::getId, Standard::getDisplayLabel));
    Map<Integer, String> subjectNames = subjectIds.isEmpty() ? Map.of()
        : subjects.findAllByOrganization_IdAndIdIn(organizationId, subjectIds).stream()
            .collect(java.util.stream.Collectors.toMap(Subject::getId, Subject::getName));
    return examRows.stream().map(exam -> toExamResponse(exam, standardNames, subjectNames)).toList();
  }

  private Map<String, Object> toExamResponse(
      Exam e, Map<Integer, String> standardNames, Map<Integer, String> subjectNames) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("organization_id", e.getOrganizationId());
    m.put("academic_year_id", e.getAcademicYearId());
    m.put("standard_id", e.getStandardId());
    m.put("subject_id", e.getSubjectId());
    m.put("standard_name", standardNames.get(e.getStandardId()));
    m.put("subject_name", subjectNames.get(e.getSubjectId()));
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
