package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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
  private final OrganizationService orgs;
  private final AcademicYearRepository years;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;

  private Integer org() {
    return current.organizationId();
  }

  private ResponseStatusException bad(String s) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, s);
  }

  private Exam require(Integer id) {
    return exams
        .findByIdAndOrganizationId(id, org())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam not found"));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Integer year, Integer standard, Integer subject) {
    Integer o = org();
    if (year == null) year = orgs.currentAcademicYearId(o);
    if (year == null) return ApiResponseDto.success(List.of());
    final Integer y = year;
    Set<Integer> allowed = familyStandards(y);
    var rows =
        exams.findAllByOrganizationIdAndAcademicYearId(o, y).stream()
            .filter(e -> standard == null || e.getStandardId().equals(standard))
            .filter(e -> subject == null || e.getSubjectId().equals(subject))
            .filter(e -> allowed == null || allowed.contains(e.getStandardId()))
            .filter(e -> allowed == null || !"DRAFT".equals(e.getStatus()))
            .sorted(Comparator.comparing(Exam::getStartDate).reversed())
            .map(this::map)
            .toList();
    return ApiResponseDto.success(rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    Exam e = require(id);
    Set<Integer> allowed = familyStandards(e.getAcademicYearId());
    if (allowed != null && ("DRAFT".equals(e.getStatus()) || !allowed.contains(e.getStandardId())))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam not found");
    return ApiResponseDto.success("Exam retrieved successfully", map(e));
  }

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> b) {
    Integer o = org();
    Integer year = num(b.get("academic_year_id"));
    if (year == null) year = orgs.currentAcademicYearId(o);
    if (year == null) throw bad("Academic year ID is required");
    Integer standard = num(b.get("standard_id")), subject = num(b.get("subject_id"));
    if (standard == null || subject == null) throw bad("Standard and subject IDs are required");
    String title = str(b.get("title")), type = str(b.get("exam_type"));
    if (title == null) throw bad("Exam title is required");
    if (!List.of("UNIT_TEST", "MONTHLY", "QUARTERLY", "HALF_YEARLY", "ANNUAL", "CUSTOM")
        .contains(type)) throw bad("Invalid exam type");
    BigDecimal max = decimal(b.get("max_marks"), new BigDecimal("100"));
    if (max.signum() <= 0 || max.compareTo(new BigDecimal("999999")) > 0)
      throw bad("Max marks must be greater than 0");
    Exam e = new Exam();
    e.setOrganizationId(o);
    e.setAcademicYearId(year);
    e.setStandardId(standard);
    e.setSubjectId(subject);
    e.setTitle(title);
    e.setExamCode(str(b.get("exam_code")));
    e.setExamType(type);
    e.setDescription(str(b.get("description")));
    e.setMaxMarks(max);
    e.setStartDate(date(b.get("start_date")));
    e.setEndDate(date(b.get("end_date")));
    e.setResultPublishDate(
        b.get("result_publish_date") == null ? null : date(b.get("result_publish_date")));
    e.setStatus(Objects.requireNonNullElse(str(b.get("status")), "ACTIVE"));
    e.setResultStatus("DRAFT");
    e.setCreatedBy(current.userId());
    return ApiResponseDto.success("Exam created successfully", map(exams.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> b) {
    Exam e = require(id);
    if (b.containsKey("title")) e.setTitle(str(b.get("title")));
    if (b.containsKey("description")) e.setDescription(str(b.get("description")));
    if (b.containsKey("exam_type")) e.setExamType(str(b.get("exam_type")));
    if (b.containsKey("max_marks")) {
      BigDecimal next = decimal(b.get("max_marks"), e.getMaxMarks());
      if (next.signum() <= 0) throw bad("Max marks must be greater than 0");
      e.setMaxMarks(next);
      for (ExamResult r : results.findAllByExamId(e.getId())) {
        r.setMaxMarks(next);
        r.setPercentage(
            r.getMarks()
                .multiply(new BigDecimal("100"))
                .divide(next, 2, java.math.RoundingMode.HALF_UP));
      }
      results.saveAll(results.findAllByExamId(e.getId()));
    }
    if (b.containsKey("start_date")) e.setStartDate(date(b.get("start_date")));
    if (b.containsKey("end_date")) e.setEndDate(date(b.get("end_date")));
    if (b.containsKey("result_publish_date"))
      e.setResultPublishDate(date(b.get("result_publish_date")));
    if (b.containsKey("status")) e.setStatus(str(b.get("status")));
    return ApiResponseDto.success("Exam updated successfully", map(exams.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Exam e = require(id);
    results.deleteAll(results.findAllByExamId(id));
    exams.delete(e);
    return ApiResponseDto.success("Exam deleted successfully", Map.of("id", id));
  }

  @Transactional
  public ApiResponseDto<?> publish(Integer id) {
    Exam e = require(id);
    e.setStatus("PUBLISHED");
    e.setResultStatus("PUBLISHED");
    e.setResultPublishDate(LocalDate.now());
    return ApiResponseDto.success("Exam results published successfully", map(exams.save(e)));
  }

  private Set<Integer> familyStandards(Integer year) {
    String role = current.role();
    if (!List.of("STUDENT", "PARENT").contains(role)) return null;
    User u = current.requireUser(current.userId());
    List<Student> kids =
        students.findAllByOrganization_Id(org()).stream()
            .filter(
                s ->
                    "STUDENT".equals(role)
                        ? s.getEmail() != null && s.getEmail().equalsIgnoreCase(u.getEmail())
                        : same(s.getParentEmail(), u.getEmail())
                            || same(s.getFatherEmail(), u.getEmail())
                            || same(s.getMotherEmail(), u.getEmail())
                            || samePhone(s.getParentPhone(), u.getPhone())
                            || samePhone(s.getFatherPhone(), u.getPhone())
                            || samePhone(s.getMotherPhone(), u.getPhone()))
            .toList();
    Set<Integer> ids = new HashSet<>();
    for (Student s : kids)
      enrollments
          .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(s.getId(), org(), year)
          .ifPresent(x -> ids.add(x.getStandard().getId()));
    return ids;
  }

  private Map<String, Object> map(Exam e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("organization_id", e.getOrganizationId());
    m.put("academic_year_id", e.getAcademicYearId());
    m.put("standard_id", e.getStandardId());
    m.put("subject_id", e.getSubjectId());
    m.put(
        "standard_name",
        standards
            .findByIdAndOrganization_Id(e.getStandardId(), org())
            .map(x -> x.getClassName())
            .orElse(null));
    m.put(
        "subject_name",
        subjects
            .findByIdAndOrganization_Id(e.getSubjectId(), org())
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

  private String str(Object x) {
    return x == null || String.valueOf(x).isBlank() ? null : String.valueOf(x).trim();
  }

  private Integer num(Object x) {
    try {
      return x == null ? null : Integer.valueOf(String.valueOf(x));
    } catch (Exception e) {
      return null;
    }
  }

  private BigDecimal decimal(Object x, BigDecimal d) {
    try {
      return x == null ? d : new BigDecimal(String.valueOf(x));
    } catch (Exception e) {
      throw bad("Invalid number");
    }
  }

  private LocalDate date(Object x) {
    try {
      return LocalDate.parse(String.valueOf(x).substring(0, 10));
    } catch (Exception e) {
      throw bad("Invalid date");
    }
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
