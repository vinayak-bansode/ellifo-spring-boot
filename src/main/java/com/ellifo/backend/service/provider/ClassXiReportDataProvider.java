package com.ellifo.backend.service.provider;

import com.ellifo.backend.service.TemplateDataProvider;
import com.ellifo.backend.entity.Exam;
import com.ellifo.backend.entity.ExamResult;
import com.ellifo.backend.entity.Skill;
import com.ellifo.backend.entity.SkillResult;
import com.ellifo.backend.repository.ExamRepository;
import com.ellifo.backend.repository.ExamResultRepository;
import com.ellifo.backend.repository.SkillRepository;
import com.ellifo.backend.repository.SkillResultRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Class XI report card layout and CBSE XI grade calculation. */
@Component
public class ClassXiReportDataProvider extends AbstractReportDataProvider implements TemplateDataProvider {
  private final CbseXiGradePolicy grading;
  private final ExamRepository exams;
  private final ExamResultRepository results;
  private final SubjectRepository subjects;
  private final SkillRepository skillRepository;
  private final SkillResultRepository skillResultRepository;

  public ClassXiReportDataProvider(
      StudentImportExportService studentService,
      OrganizationRepository organizationRepository,
      UserRepository userRepository,
      AttendanceRepository attendanceRepository,
      CbseXiGradePolicy grading,
      ExamRepository exams,
      ExamResultRepository results,
      SubjectRepository subjects,
      SkillRepository skillRepository,
      SkillResultRepository skillResultRepository) {
    super(studentService, organizationRepository, userRepository, attendanceRepository);
    this.grading = grading;
    this.exams = exams;
    this.results = results;
    this.subjects = subjects;
    this.skillRepository = skillRepository;
    this.skillResultRepository = skillResultRepository;
  }

  @Override
  public boolean supportsTemplate(String key) {
    return key.contains("report-cards/class-xi");
  }

  @Override
  @org.springframework.transaction.annotation.Transactional(readOnly = true)
  public Map<String, Object> prepareTemplateData(String name, Map<String, Object> config,
      Integer studentId, Integer organizationId, Integer yearId) {
    Map<String, Object> out = prepareCommon(config, studentId, organizationId, yearId);
    Integer standardId = configuredStandardId(config);
    List<Integer> ids = ReportExamSelection.ids(config);
    ClassXiExamData examData = classXiExamData(ids, organizationId, yearId, studentId);
    ReportExamSelection.validate(ids, examData.exams(), standardId,
        new ArrayList<>(examData.resultsByExam().values()));
    List<Map<String, Object>> subjectRows =
        classXiSubjectRows(config, examData.exams(), examData.resultsByExam(), examData.subjectsById());
    ClassXiTotals totals = classXiTotals(subjectRows);
    Map<String, Object> skillData = buildSkillResultData(config, studentId, organizationId, yearId, standardId);
    addClassXiReportSections(
        out, config, ids, organizationId, yearId, studentId, standardId,
        subjectRows, totals, skillData);
    return out;
  }

  private Integer configuredStandardId(Map<String, Object> config) {
    return parseInteger(config.getOrDefault("standardId",
        config.getOrDefault("standard_id", config.getOrDefault("classId", config.get("class_id")))));
  }

  /** Loads all exam, mark, and subject rows in bulk before building per-subject report data. */
  private ClassXiExamData classXiExamData(
      List<Integer> examIds, Integer organizationId, Integer yearId, Integer studentId) {
    List<Exam> examRows = examIds.isEmpty() ? List.of()
        : exams.findAllByOrganizationIdAndAcademicYearIdAndIdIn(organizationId, yearId, examIds);
    List<ExamResult> resultRows = examIds.isEmpty() ? List.of()
        : results.findAllForStudent(examIds, organizationId, yearId, studentId);
    Map<Integer, ExamResult> resultByExam = new HashMap<>();
    resultRows.forEach(result -> resultByExam.put(result.getExamId(), result));
    Map<Integer, com.ellifo.backend.entity.Subject> subjectById = subjects
        .findAllByOrganization_IdAndIdIn(
            organizationId,
            examRows.stream().map(Exam::getSubjectId).filter(java.util.Objects::nonNull).distinct().toList())
        .stream()
        .collect(java.util.stream.Collectors.toMap(
            com.ellifo.backend.entity.Subject::getId, subject -> subject));
    return new ClassXiExamData(examRows, resultByExam, subjectById);
  }

  private List<Map<String, Object>> classXiSubjectRows(
      Map<String, Object> config,
      List<Exam> examRows,
      Map<Integer, ExamResult> resultsByExam,
      Map<Integer, com.ellifo.backend.entity.Subject> subjectsById) {
    Map<Integer, Map<String, Object>> bySubject = new LinkedHashMap<>();
    for (Exam exam : examRows) {
      ExamResult result = resultsByExam.get(exam.getId());
      if (result == null)
        continue;
      var subject = subjectsById.get(exam.getSubjectId());
      String term = normalizeExamTerm(config, exam);
      Map<String, Object> row = bySubject.computeIfAbsent(exam.getSubjectId(), id -> {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", subject == null ? "N/A" : subject.getCode());
        m.put("name", subject == null ? exam.getTitle() : subject.getName());
        m.put("pt1Max", "-");
        m.put("pt1Obt", "-");
        m.put("hyMax", "-");
        m.put("hyObt", "-");
        m.put("pt2Max", "-");
        m.put("pt2Obt", "-");
        m.put("annualMax", "-");
        m.put("annualObt", "-");
        m.put("total", 0d);
        m.put("maxTotal", 0d);
        return m;
      });
      double marks = parseNumber(result.getMarks()), maxMarks = parseNumber(result.getMaxMarks());
      row.put(term + "Max", maxMarks);
      row.put(term + "Obt", marks);
      row.put("total", parseNumber(row.get("total")) + marks);
      row.put("maxTotal", parseNumber(row.get("maxTotal")) + maxMarks);
      row.put("grade", grading.gradePercentage(parseNumber(row.get("total")) / Math.max(1, parseNumber(row.get("maxTotal"))) * 100));
    }
    return new ArrayList<>(bySubject.values());
  }

  private ClassXiTotals classXiTotals(List<Map<String, Object>> subjectRows) {
    double maximumMarks = subjectRows.stream().mapToDouble(subject -> parseNumber(subject.get("maxTotal"))).sum();
    double obtainedMarks = subjectRows.stream().mapToDouble(subject -> parseNumber(subject.get("total"))).sum();
    double percentage = maximumMarks == 0 ? 0 : roundToTwoDecimals(obtainedMarks / maximumMarks * 100);
    return new ClassXiTotals(maximumMarks, obtainedMarks, percentage, grading.gradePercentage(percentage));
  }

  private void addClassXiReportSections(
      Map<String, Object> out,
      Map<String, Object> config,
      List<Integer> examIds,
      Integer organizationId,
      Integer yearId,
      Integer studentId,
      Integer standardId,
      List<Map<String, Object>> subjectRows,
      ClassXiTotals totals,
      Map<String, Object> skillData) {
    double max = totals.maximumMarks();
    double obtained = totals.obtainedMarks();
    String grade = totals.grade();
    out.put("subjects", subjectRows);
    out.put("skills", skillData);
    out.put("skillResults", skillData);
    out.put("standardSkills", buildClassSkillRows(skillData, standardId));
    out.put("overall", buildOverallResultSummary(
        examIds, organizationId, yearId, studentId, obtained, max, totals.percentage(), grade));
    out.put("total", Map.of("maxMarks", max, "obtainedMarks", obtained, "totalMarks", max, "totalObtained", obtained));
    Object rank = ((Map<?, ?>) out.get("overall")).get("rank");
    out.put("summary", Map.of("totalMarks", max, "totalObtained", obtained, "percentage", totals.percentage(), "overallGrade", grade,
        "grade", grade, "rank", rank));
    Object report = out.get("report");
    Object academicYear = report instanceof Map<?, ?> m ? m.get("academicYear") : "N/A";
    out.put("term", Map.of("title", config.getOrDefault("termTitle", "Progress Report"), "academicYear", academicYear));
    out.put("grading", grading.getGradeMetadata());
    out.put("marks", classXiMarksRows(subjectRows));
  }

  private List<Map<String, Object>> classXiMarksRows(List<Map<String, Object>> subjectRows) {
    return subjectRows.stream()
        .map(
            subject -> Map.<String, Object>of(
                "serialNo", subjectRows.indexOf(subject) + 1,
                "subject", subject.get("name"),
                "total", subject.get("maxTotal"),
                "obtained", subject.get("total"),
                "grade", subject.getOrDefault("grade", "N/A"),
                "remark", ""))
        .toList();
  }

  private record ClassXiExamData(
      List<Exam> exams,
      Map<Integer, ExamResult> resultsByExam,
      Map<Integer, com.ellifo.backend.entity.Subject> subjectsById) {}

  private record ClassXiTotals(double maximumMarks, double obtainedMarks, double percentage, String grade) {}

  private Integer parseInteger(Object value) {
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private List<Integer> extractIds(Object raw) {
    List<Integer> found = new ArrayList<>();
    if (raw instanceof Map<?, ?> map) {
      if (map.get("id") != null)
        found.addAll(extractIds(map.get("id")));
      else
        map.values().forEach(v -> found.addAll(extractIds(v)));
    } else if (raw instanceof Iterable<?> values)
      values.forEach(v -> found.addAll(extractIds(v)));
    else {
      Integer id = parseInteger(raw);
      if (id != null)
        found.add(id);
    }
    return found.stream().distinct().toList();
  }

  private Object firstConfiguredValue(Map<String, Object> map, String... keys) {
    for (String key : keys)
      if (map.get(key) != null)
        return map.get(key);
    return null;
  }

  private double parseNumber(Object value) {
    try {
      return value instanceof BigDecimal d ? d.doubleValue() : Double.parseDouble(String.valueOf(value));
    } catch (Exception e) {
      return 0;
    }
  }

  private double roundToTwoDecimals(double value) {
    return Math.round(value * 100.0) / 100.0;
  }

  private Map<String, Object> buildOverallResultSummary(List<Integer> ids, Integer org, Integer year, Integer student, double obtained,
      double max, double percentage, String grade) {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("totalObtained", obtained);
    out.put("totalMax", max);
    out.put("percentage", percentage);
    out.put("grade", grade);
    out.put("result", percentage >= 33 ? "Passed" : "Fail");
    if (ids.isEmpty()) {
      out.put("rank", 0);
      out.put("percentile", 0);
      out.put("totalStudents", 0);
      return out;
    }
    long count = results.countStudents(ids, org, year);
    BigDecimal total = results.totalForStudent(ids, org, year, student);
    long more = results.countScoringMore(ids, org, year, total), less = results.countScoringLess(ids, org, year, total);
    out.put("rank", more + 1);
    out.put("percentile", count == 0 ? 0 : roundToTwoDecimals((double) less / count * 100));
    out.put("totalStudents", count);
    return out;
  }

  private Map<String, Object> buildSkillResultData(Map<String, Object> config, Integer student, Integer org, Integer year,
      Integer standard) {
    List<Integer> ids = extractIds(firstConfiguredValue(config, "skillIds", "skillIdsList", "skills"));
    if (ids.isEmpty())
      return Map.of("school", List.of(), "class", Map.of(), "subject", Map.of());
    List<Skill> rows = skillRepository.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(ids, org);
    List<SkillResult> results = skillResultRepository
        .findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(org, year, student, ids);
    Map<Integer, List<SkillResult>> grouped = new HashMap<>();
    results.forEach(r -> grouped.computeIfAbsent(r.getSkillId(), k -> new ArrayList<>()).add(r));
    List<Map<String, Object>> school = new ArrayList<>();
    Map<String, List<Map<String, Object>>> classes = new LinkedHashMap<>(), subjects = new LinkedHashMap<>();
    for (Skill skill : rows) {
      List<SkillResult> matches = grouped.getOrDefault(skill.getId(), List.of());
      SkillResult latest = matches.isEmpty() ? null : matches.get(0);
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", skill.getId());
      row.put("name", skill.getName());
      row.put("level", skill.getLevel());
      row.put("subjectId", skill.getSubjectId());
      row.put("standardId", skill.getStandardId());
      row.put("options", skill.getOptions());
      row.put("data", latest == null ? null : latest.getData());
      row.put("result", latest == null ? "-"
          : latest.getData() != null ? latest.getData().getOrDefault("grade", latest.getValue()) : latest.getValue());
      row.put("resultTerm", latest == null ? null : latest.getTerm());
      row.put("comment", latest == null ? "-" : latest.getComment());
      if ("Subject".equals(skill.getLevel()) && skill.getSubjectId() != null)
        subjects.computeIfAbsent(skill.getSubjectId().toString(), k -> new ArrayList<>()).add(row);
      else if ("Class".equals(skill.getLevel()) && skill.getStandardId() != null)
        classes.computeIfAbsent(skill.getStandardId().toString(), k -> new ArrayList<>()).add(row);
      else
        school.add(row);
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("school", school);
    result.put("class", classes);
    result.put("subject", subjects);
    return result;
  }

  private List<Map<String, Object>> buildClassSkillRows(Map<String, Object> skills, Integer standard) {
    Object rows = ((Map<?, ?>) skills.get("class")).get(standard == null ? "" : standard.toString());
    return rows instanceof List<?> l ? (List<Map<String, Object>>) l : (List<Map<String, Object>>) skills.get("school");
  }

  private String normalizeExamTerm(Map<String, Object> config, Exam exam) {
    Object configured = config.containsKey("exams") ? config.get("exams") : config.get("examIds");
    if (configured instanceof Map<?, ?> map) {
      for (var entry : map.entrySet()) {
        if (isExamIdIncluded(entry.getValue(), exam.getId())) {
          String key = String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
          if (key.contains("pt2") || key.contains("unit2"))
            return "pt2";
          if (key.contains("annual") || key.contains("term2") || key.contains("final"))
            return "annual";
          if (key.contains("hy") || key.contains("half") || key.contains("term1"))
            return "hy";
          return "pt1";
        }
      }
    }
    return switch (exam.getExamType()) {
      case ANNUAL -> "annual";
      case QUARTERLY, HALF_YEARLY -> "hy";
      default -> "pt1";
    };
  }

  private boolean isExamIdIncluded(Object value, Integer examId) {
    if (value instanceof Number number)
      return number.intValue() == examId;
    if (value instanceof Iterable<?> values) {
      for (Object item : values)
        if (isExamIdIncluded(item, examId))
          return true;
    } else if (value instanceof Map<?, ?> map) {
      for (Object item : map.values())
        if (isExamIdIncluded(item, examId))
          return true;
    } else if (value != null) {
      try {
        return Integer.parseInt(value.toString()) == examId;
      } catch (NumberFormatException ignored) {
        return false;
      }
    }
    return false;
  }
}
