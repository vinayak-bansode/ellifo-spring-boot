package com.ellifo.backend.service;

import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Spring equivalent of the shared Node BaseProvider and template provider factory. */
@Service
@RequiredArgsConstructor
public class ReportDataProviderService {
  private final StudentImportExportService studentService;
  private final OrganizationRepository organizationRepository;
  private final UserRepository userRepository;
  private final AttendanceRepository attendanceRepository;
  private final ExamRepository examRepository;
  private final ExamResultRepository examResultRepository;
  private final SkillRepository skillRepository;
  private final SkillResultRepository skillResultRepository;
  private final SubjectRepository subjectRepository;

  @Transactional(readOnly = true)
  public Map<String, Object> generate(
      String templateKey,
      Map<String, Object> config,
      Integer studentId,
      Integer orgId,
      Integer yearId) {
    Integer standardId = integer(first(config, "standardId", "standard_id", "classId", "class_id"));
    Map<String, Object> student =
        studentService.studentsByStandard(orgId, standardId, yearId).stream()
            .filter(row -> studentId.equals(integer(row.get("id"))))
            .findFirst()
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student not found in the selected class/year"));
    Map<String, Object> output = new LinkedHashMap<>(config);
    output.put("school", school(orgId));
    Map<String, Object> studentData = new LinkedHashMap<>(student);
    studentData.put(
        "name",
        join(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
    studentData.put("rollNo", student.get("roll_number"));
    studentData.put("classDiv", join(student.get("class_name"), student.get("section_name")));
    studentData.put("classSection", join(student.get("class_name"), student.get("section_name")));
    studentData.put(
        "registration_number", first(student, "registration_number", "admission_number"));
    LocalDate from = date(first(config, "fromDate", "startDate")),
        to = date(first(config, "toDate", "endDate"));
    String attendance = String.valueOf(student.getOrDefault("attendance_percentage", "N/A"));
    if (from != null && to != null) {
      var rows =
          attendanceRepository.findAllByOrganization_IdAndStudent_IdAndAttendanceDateBetween(
              orgId, studentId, from, to);
      if (!rows.isEmpty()) {
        long present = rows.stream().filter(Attendance::isPresent).count();
        attendance = present + "/" + rows.size();
      }
    }
    studentData.put("attendance", attendance);
    output.put("student", studentData);
    Map<String, Object> report = new LinkedHashMap<>();
    report.put("academicYear", student.getOrDefault("academic_year_name", "N/A"));
    report.put(
        "generatedDate",
        LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)));
    output.put("report", report);
    output.put("signatures", signatures(config, orgId));
    String key = templateKey.toLowerCase(Locale.ROOT).replace(".html", "");
    if (key.contains("preschool")) {
      fillSkills(output, config, studentId, orgId, yearId, standardId);
      return output;
    }
    if (key.contains("class-xi")) {
      fillClassXi(output, config, studentId, orgId, yearId, standardId);
      return output;
    }
    if (key.contains("report-cards") || key.contains("report_card") || key.contains("2026-1")) {
      fillStandardReport(output, config, studentId, orgId, yearId);
      return output;
    }
    // Student, ID card, LC, bonafide, and certificate providers share BaseProvider data.
    if (key.contains("lc/")) {
      Map<String, Object> lc = new LinkedHashMap<>();
      lc.put("leavingReason", config.getOrDefault("leavingReason", "Completed Course"));
      lc.put("conduct", config.getOrDefault("conduct", "Good"));
      lc.put("progress", config.getOrDefault("progress", "Satisfactory"));
      lc.put("remarks", config.getOrDefault("remarks", ""));
      lc.put("dateOfLeaving", config.getOrDefault("dateOfLeaving", LocalDate.now().toString()));
      output.put("lc", lc);
    }
    if (key.contains("bf/") || key.contains("bonafide"))
      output.put(
          "certificate",
          Map.of(
              "purpose",
              config.getOrDefault("purpose", "General Purpose"),
              "issueDate",
              config.getOrDefault("issueDate", LocalDate.now().toString())));
    return output;
  }

  private void fillStandardReport(
      Map<String, Object> out, Map<String, Object> config, Integer sid, Integer org, Integer year) {
    List<Integer> ids = examIds(config);
    List<Exam> exams =
        ids.isEmpty()
            ? List.of()
            : examRepository.findAllByOrganizationIdAndAcademicYearIdAndIdIn(org, year, ids);
    List<ExamResult> results =
        ids.isEmpty() ? List.of() : examResultRepository.findAllForStudent(ids, org, year, sid);
    Map<Integer, ExamResult> byExam = new HashMap<>();
    results.forEach(r -> byExam.put(r.getExamId(), r));
    Map<Integer, Map<String, Object>> subjects = new LinkedHashMap<>();
    for (Exam exam : exams) {
      ExamResult r = byExam.get(exam.getId());
      if (r == null) continue;
      var subject =
          subjectRepository.findByIdAndOrganization_Id(exam.getSubjectId(), org).orElse(null);
      Map<String, Object> sub =
          subjects.computeIfAbsent(
              exam.getSubjectId(),
              id -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("serialNo", subjects.size() + 1);
                m.put("code", subject == null ? "N/A" : subject.getCode());
                m.put("name", subject == null ? exam.getTitle() : subject.getName());
                m.put("totalMarks", 0d);
                m.put("obtainedMarks", 0d);
                return m;
              });
      double max = num(r.getMaxMarks()), obt = num(r.getMarks());
      sub.put("totalMarks", num(sub.get("totalMarks")) + max);
      sub.put("obtainedMarks", num(sub.get("obtainedMarks")) + obt);
      sub.put(
          "grade",
          grade(
              num(sub.get("obtainedMarks")) / Math.max(1, num(sub.get("totalMarks"))) * 100,
              false));
    }
    List<Map<String, Object>> list = new ArrayList<>(subjects.values());
    double total = list.stream().mapToDouble(s -> num(s.get("totalMarks"))).sum(),
        obt = list.stream().mapToDouble(s -> num(s.get("obtainedMarks"))).sum();
    double pct = total == 0 ? 0 : round(obt / total * 100);
    String g = grade(pct, false);
    out.put("subjects", list);
    out.put(
        "marks",
        list.stream()
            .map(
                s ->
                    Map.of(
                        "serialNo",
                        s.get("serialNo"),
                        "subject",
                        s.get("name"),
                        "total",
                        s.get("totalMarks"),
                        "obtained",
                        s.get("obtainedMarks"),
                        "grade",
                        s.getOrDefault("grade", "N/A"),
                        "remark",
                        ""))
            .toList());
    out.put("overall", overall(ids, org, year, sid, obt, total, pct, g, false));
    out.put(
        "total",
        Map.of("maxMarks", total, "obtainedMarks", obt, "totalMarks", total, "totalObtained", obt));
    out.put(
        "summary",
        Map.of(
            "totalMarks",
            total,
            "totalObtained",
            obt,
            "percentage",
            pct,
            "overallGrade",
            g,
            "grade",
            g,
            "rank",
            ((Map<?, ?>) out.get("overall")).get("rank")));
    out.put(
        "term",
        Map.of(
            "title",
            first(config, "termTitle", "termName", "term") == null
                ? "Progress Report"
                : first(config, "termTitle", "termName", "term"),
            "academicYear",
            ((Map<?, ?>) out.get("report")).get("academicYear")));
    out.put("grading", grading());
  }

  private void fillClassXi(
      Map<String, Object> out,
      Map<String, Object> config,
      Integer sid,
      Integer org,
      Integer year,
      Integer standard) {
    List<Integer> ids = examIds(config);
    List<Exam> exams =
        ids.isEmpty()
            ? List.of()
            : examRepository.findAllByOrganizationIdAndAcademicYearIdAndIdIn(org, year, ids);
    List<ExamResult> results =
        ids.isEmpty() ? List.of() : examResultRepository.findAllForStudent(ids, org, year, sid);
    Map<Integer, ExamResult> byExam = new HashMap<>();
    results.forEach(r -> byExam.put(r.getExamId(), r));
    Map<Integer, Map<String, Object>> subjects = new LinkedHashMap<>();
    for (Exam exam : exams) {
      ExamResult r = byExam.get(exam.getId());
      if (r == null) continue;
      var subject =
          subjectRepository.findByIdAndOrganization_Id(exam.getSubjectId(), org).orElse(null);
      String term = normalizeTerm(config, exam);
      Map<String, Object> sub =
          subjects.computeIfAbsent(
              exam.getSubjectId(),
              id -> {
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
      sub.put(term + "Max", num(r.getMaxMarks()));
      sub.put(term + "Obt", num(r.getMarks()));
      sub.put("total", num(sub.get("total")) + num(r.getMarks()));
      sub.put("maxTotal", num(sub.get("maxTotal")) + num(r.getMaxMarks()));
      sub.put(
          "grade",
          grade(num(sub.get("total")) / Math.max(1, num(sub.get("maxTotal"))) * 100, true));
    }
    List<Map<String, Object>> list = new ArrayList<>(subjects.values());
    double total = list.stream().mapToDouble(s -> num(s.get("maxTotal"))).sum(),
        obt = list.stream().mapToDouble(s -> num(s.get("total"))).sum();
    double pct = total == 0 ? 0 : round(obt / total * 100);
    String g = grade(pct, true);
    Map<String, Object> skills = skills(config, sid, org, year, standard);
    out.put("subjects", list);
    out.put("skills", skills);
    out.put("skillResults", skills);
    out.put("standardSkills", classSkills(skills, standard));
    out.put("overall", overall(ids, org, year, sid, obt, total, pct, g, true));
    out.put(
        "total",
        Map.of("maxMarks", total, "obtainedMarks", obt, "totalMarks", total, "totalObtained", obt));
    out.put(
        "summary",
        Map.of(
            "totalMarks",
            total,
            "totalObtained",
            obt,
            "percentage",
            pct,
            "overallGrade",
            g,
            "grade",
            g,
            "rank",
            ((Map<?, ?>) out.get("overall")).get("rank")));
    out.put(
        "term",
        Map.of(
            "title",
            config.getOrDefault("termTitle", "Progress Report"),
            "academicYear",
            ((Map<?, ?>) out.get("report")).get("academicYear")));
    out.put("grading", grading());
    out.put(
        "marks",
        list.stream()
            .map(
                s ->
                    Map.of(
                        "serialNo",
                        list.indexOf(s) + 1,
                        "subject",
                        s.get("name"),
                        "total",
                        s.get("maxTotal"),
                        "obtained",
                        s.get("total"),
                        "grade",
                        s.getOrDefault("grade", "N/A"),
                        "remark",
                        ""))
            .toList());
  }

  private void fillSkills(
      Map<String, Object> out,
      Map<String, Object> config,
      Integer sid,
      Integer org,
      Integer year,
      Integer standard) {
    Map<String, Object> skills = skills(config, sid, org, year, standard);
    List<Map<String, Object>> selected = classSkills(skills, standard);
    out.put("skills", skills);
    out.put("skillResults", skills);
    out.put("standardSkills", selected);
    out.put(
        "subjects",
        selected.stream()
            .map(
                s -> {
                  Map<?, ?> data = s.get("data") instanceof Map<?, ?> m ? m : Map.of();
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("name", s.get("name"));
                  m.put("grade", mapValue(data, "field_1", s.get("result")));
                  m.put("improve", mapValue(data, "field_2", "-"));
                  m.put("comment", mapValue(data, "field_3", s.getOrDefault("comment", "-")));
                  return m;
                })
            .toList());
    Map<?, ?> student = out.get("student") instanceof Map<?, ?> m ? m : Map.of();
    out.put("student", new LinkedHashMap<>(student));
  }

  private Map<String, Object> skills(
      Map<String, Object> config, Integer sid, Integer org, Integer year, Integer standard) {
    List<Integer> ids = ids(first(config, "skillIds", "skillIdsList", "skills"));
    if (ids.isEmpty()) return Map.of("school", List.of(), "class", Map.of(), "subject", Map.of());
    List<Skill> skills =
        skillRepository.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(ids, org);
    List<SkillResult> results =
        skillResultRepository
            .findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(
                org, year, sid, ids);
    Map<Integer, List<SkillResult>> resultMap = new HashMap<>();
    results.forEach(r -> resultMap.computeIfAbsent(r.getSkillId(), k -> new ArrayList<>()).add(r));
    List<Map<String, Object>> school = new ArrayList<>();
    Map<String, List<Map<String, Object>>> classes = new LinkedHashMap<>(),
        subjects = new LinkedHashMap<>();
    for (Skill skill : skills) {
      List<SkillResult> rs = resultMap.getOrDefault(skill.getId(), List.of());
      SkillResult latest = rs.isEmpty() ? null : rs.get(0);
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", skill.getId());
      row.put("name", skill.getName());
      row.put("level", skill.getLevel());
      row.put("subjectId", skill.getSubjectId());
      row.put("standardId", skill.getStandardId());
      row.put("options", skill.getOptions());
      row.put("data", latest == null ? null : latest.getData());
      row.put(
          "result",
          latest == null
              ? "-"
              : latest.getData() != null
                  ? latest.getData().getOrDefault("grade", latest.getValue())
                  : latest.getValue());
      row.put("resultTerm", latest == null ? null : latest.getTerm());
      row.put("comment", latest == null ? "-" : latest.getComment());
      if ("Subject".equals(skill.getLevel()) && skill.getSubjectId() != null)
        subjects.computeIfAbsent(skill.getSubjectId().toString(), k -> new ArrayList<>()).add(row);
      else if ("Class".equals(skill.getLevel()) && skill.getStandardId() != null)
        classes.computeIfAbsent(skill.getStandardId().toString(), k -> new ArrayList<>()).add(row);
      else school.add(row);
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("school", school);
    result.put("class", classes);
    result.put("subject", subjects);
    return result;
  }

  private List<Map<String, Object>> classSkills(Map<String, Object> skills, Integer standard) {
    Object rows =
        ((Map<?, ?>) skills.get("class")).get(standard == null ? "" : standard.toString());
    return rows instanceof List<?> l
        ? (List<Map<String, Object>>) l
        : (List<Map<String, Object>>) skills.get("school");
  }

  private Map<String, Object> overall(
      List<Integer> ids,
      Integer org,
      Integer year,
      Integer sid,
      double obtained,
      double max,
      double percentage,
      String grade,
      boolean xi) {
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
    long count = examResultRepository.countStudents(ids, org, year);
    BigDecimal total = examResultRepository.totalForStudent(ids, org, year, sid);
    long more = examResultRepository.countScoringMore(ids, org, year, total),
        less = examResultRepository.countScoringLess(ids, org, year, total);
    out.put("rank", more + 1);
    out.put("percentile", count == 0 ? 0 : round((double) less / count * 100));
    out.put("totalStudents", count);
    return out;
  }

  private Map<String, Object> school(Integer org) {
    Organization o = organizationRepository.findById(org).orElseThrow();
    Map<String, Object> s = new LinkedHashMap<>();
    s.put("id", o.getId());
    s.put("name", o.getName());
    s.put("logo", o.getLogoUrl());
    s.put(
        "logoHtml",
        o.getLogoUrl() == null
            ? ""
            : "<img src=\"" + o.getLogoUrl() + "\" style=\"max-height: 70px;\" />");
    s.put("address", o.getAddress());
    s.put("city", o.getCity());
    s.put("state", o.getState());
    s.put("country", o.getCountry());
    s.put("postalCode", o.getPostalCode());
    s.put("fullAddress", join(o.getAddress(), o.getCity(), o.getState(), o.getPostalCode()));
    s.put("phone", o.getPhone());
    s.put("email", o.getEmail());
    s.put("website", o.getWebsite());
    s.put("udiseCode", o.getUdiseCode());
    s.put("affiliationNo", o.getAffiliationNumber());
    s.put("gstNo", o.getGstNumber());
    s.put("panNo", o.getPanNumber());
    s.put("stamp", o.getStampUrl());
    s.put("principalSignature", o.getPrincipalSignatureUrl());
    s.put("description", o.getDescription());
    s.put("extraData", o.getExtraData());
    return s;
  }

  private Map<String, Object> signatures(Map<String, Object> config, Integer org) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("classTeacher", "N/A");
    result.put("principal", "N/A");
    Map<String, Object> people = new LinkedHashMap<>();
    people.put("classTeacher", first(config, "classTeacherId", "classTeacher"));
    people.put("principal", first(config, "principalId", "principal"));
    people.forEach(
        (role, raw) -> {
          Integer id = integer(raw);
          if (id != null)
            userRepository
                .findByIdAndOrganization_Id(id, org)
                .ifPresent(
                    u -> {
                      String name = join(u.getFirstName(), u.getLastName());
                      result.put(role, name);
                      result.put(role + "Url", u.getDigitalSignature());
                    });
        });
    Object raw = config.get("staff");
    if (raw instanceof Map<?, ?> staff)
      staff.forEach(
          (k, v) -> {
            Integer id = integer(v);
            if (id != null)
              userRepository
                  .findByIdAndOrganization_Id(id, org)
                  .ifPresent(
                      u -> {
                        result.put(k.toString(), join(u.getFirstName(), u.getLastName()));
                        result.put(k + "Url", u.getDigitalSignature());
                      });
          });
    return result;
  }

  private String normalizeTerm(Map<String, Object> cfg, Exam exam) {
    Object exams = first(cfg, "exams", "examIds");
    if (exams instanceof Map<?, ?> map)
      for (var e : map.entrySet())
        if (ids(e.getValue()).contains(exam.getId())) {
          String key =
              String.valueOf(e.getKey()).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
          if (key.contains("pt2") || key.contains("unit2")) return "pt2";
          if (key.contains("annual") || key.contains("term2") || key.contains("final"))
            return "annual";
          if (key.contains("hy") || key.contains("half") || key.contains("term1")) return "hy";
          return "pt1";
        }
    return switch (exam.getExamType()) {
      case "ANNUAL" -> "annual";
      case "QUARTERLY", "HALF_YEARLY" -> "hy";
      default -> "pt1";
    };
  }

  private List<Integer> examIds(Map<String, Object> cfg) {
    return ids(first(cfg, "examIds", "exams"));
  }

  private List<Integer> ids(Object raw) {
    List<Integer> result = new ArrayList<>();
    if (raw instanceof Map<?, ?> m) {
      if (m.get("id") != null) result.addAll(ids(m.get("id")));
      else m.values().forEach(v -> result.addAll(ids(v)));
    } else if (raw instanceof Collection<?> c) c.forEach(v -> result.addAll(ids(v)));
    else {
      Integer n = integer(raw);
      if (n != null) result.add(n);
    }
    return result.stream().distinct().toList();
  }

  private Object first(Map<String, Object> m, String... keys) {
    for (String k : keys) if (m.get(k) != null) return m.get(k);
    return null;
  }

  private Object mapValue(Map<?, ?> map, String key, Object fallback) {
    Object value = map.get(key);
    return value == null ? fallback : value;
  }

  private Integer integer(Object v) {
    if (v instanceof Number n) return n.intValue();
    try {
      return v == null ? null : Integer.valueOf(v.toString());
    } catch (Exception e) {
      return null;
    }
  }

  private double num(Object v) {
    try {
      return v instanceof BigDecimal b ? b.doubleValue() : Double.parseDouble(String.valueOf(v));
    } catch (Exception e) {
      return 0;
    }
  }

  private double round(double n) {
    return Math.round(n * 100.0) / 100.0;
  }

  private String grade(double n, boolean xi) {
    if (xi)
      return n >= 91
          ? "A1"
          : n >= 81
              ? "A2"
              : n >= 71
                  ? "B1"
                  : n >= 61 ? "B2" : n >= 51 ? "C1" : n >= 41 ? "C2" : n >= 33 ? "D" : "E";
    return n >= 92
        ? "O"
        : n >= 82 ? "A+" : n >= 72 ? "A" : n >= 62 ? "B+" : n >= 52 ? "B" : n >= 36 ? "C" : "Fail";
  }

  private Map<String, Object> grading() {
    return Map.of(
        "ranges",
        List.of("91-100", "81-90", "71-80", "61-70", "51-60", "41-50", "33-40", "32 & below"),
        "labels",
        List.of("A1", "A2", "B1", "B2", "C1", "C2", "D", "E"));
  }

  private String join(Object... parts) {
    return Arrays.stream(parts)
        .filter(Objects::nonNull)
        .map(Object::toString)
        .map(String::trim)
        .filter(s -> !s.isBlank())
        .collect(java.util.stream.Collectors.joining(" "));
  }

  private LocalDate date(Object raw) {
    try {
      return raw == null ? null : LocalDate.parse(raw.toString().substring(0, 10));
    } catch (Exception ex) {
      return null;
    }
  }
}
