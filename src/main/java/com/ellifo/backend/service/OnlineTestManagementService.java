package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OnlineTestManagementService {
  private final OnlineTestRepository tests;
  private final OnlineTestQuestionRepository questions;
  private final OnlineTestOptionRepository options;
  private final OnlineTestAttemptRepository attempts;
  private final OnlineTestAnswerRepository answers;
  private final StudentStandardRepository studentStandards;
  private final StudentRepository students;
  private final SubjectRepository subjects;
  private final CurrentUserService currentUser;

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> body) {
    int org = currentUser.organizationId();
    User actor = currentUser.requireUser(currentUser.userId());
    int year = year(actor);
    int standard = num(body.get("standard_id"), "standard_id"),
        subject = num(body.get("subject_id"), "subject_id");
    String title = str(body.get("title"));
    List<Map<String, Object>> qs = questionPayload(body.get("questions"));
    validate(qs);
    if (subjects.findByIdAndOrganization_Id(subject, org).isEmpty())
      throw new IllegalArgumentException("Subject not found");
    OnlineTest t = new OnlineTest();
    t.setOrganizationId(org);
    t.setAcademicYearId(year);
    t.setStandardId(standard);
    t.setSubjectId(subject);
    t.setTeacherId(actor.getId());
    t.setTitle(title);
    t.setInstructions(str(body.get("instructions")));
    t.setDurationMinutes(
        body.get("duration_minutes") == null
            ? 30
            : num(body.get("duration_minutes"), "duration_minutes"));
    t.setTotalMarks(total(qs));
    t.setStatus("DRAFT");
    t.setPublicToken(UUID.randomUUID().toString());
    t.setCreatedAt(Instant.now());
    t.setUpdatedAt(Instant.now());
    tests.save(t);
    replaceQuestions(t, qs);
    return ApiResponseDto.success("Online test created successfully", view(t, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Map<String, String> query) {
    int org = currentUser.organizationId();
    String role = currentUser.role();
    List<OnlineTest> rows = tests.findAllByOrganizationIdOrderByCreatedAtDesc(org);
    if (query.containsKey("standard_id")) {
      int id = Integer.valueOf(query.get("standard_id"));
      rows = rows.stream().filter(t -> t.getStandardId() == id).toList();
    }
    if (query.containsKey("subject_id")) {
      int id = Integer.valueOf(query.get("subject_id"));
      rows = rows.stream().filter(t -> t.getSubjectId() == id).toList();
    }
    if (query.containsKey("status"))
      rows = rows.stream().filter(t -> query.get("status").equals(t.getStatus())).toList();
    List<Student> family = null;
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      User u = currentUser.requireUser(currentUser.userId());
      family =
          "STUDENT".equals(role)
              ? students
                  .findFirstByOrganization_IdAndEmailIgnoreCase(org, u.getEmail())
                  .map(List::of)
                  .orElse(List.of())
              : students.findAllByOrganization_IdAndParentEmailIgnoreCase(org, u.getEmail());
      if (query.get("student_id") != null)
        family =
            family.stream()
                .filter(s -> s.getId().equals(Integer.valueOf(query.get("student_id"))))
                .toList();
      Set<Integer> standards = new HashSet<>();
      Integer currentYear =
          u.getOrganization().getCurrentAcademicYear() == null
              ? null
              : u.getOrganization().getCurrentAcademicYear().getId();
      if (currentYear != null)
        for (Student s : family)
          studentStandards
              .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(s.getId(), org, currentYear)
              .ifPresent(ss -> standards.add(ss.getStandard().getId()));
      rows =
          rows.stream()
              .filter(
                  t ->
                      standards.contains(t.getStandardId())
                          && Set.of("ACTIVE", "CLOSED").contains(t.getStatus()))
              .toList();
    }
    final List<Student> familyStudents = family;
    List<Map<String, Object>> data =
        rows.stream()
            .map(
                t -> {
                  Map<String, Object> m = view(t, false);
                  m.put(
                      "question_count",
                      questions.findAllByTestIdOrderByOrderIndex(t.getId()).size());
                  if (familyStudents == null) {
                    m.put(
                        "submitted_count", attempts.countByTestIdAndStatus(t.getId(), "SUBMITTED"));
                    m.put(
                        "total_students",
                        studentStandards.countByOrganization_IdAndAcademicYear_IdAndStandard_Id(
                            org, t.getAcademicYearId(), t.getStandardId()));
                  } else {
                    m.put(
                        "my_attempt",
                        familyStudents.stream()
                            .map(
                                s ->
                                    attempts
                                        .findByTestIdAndStudentId(t.getId(), s.getId())
                                        .orElse(null))
                            .filter(Objects::nonNull)
                            .max(Comparator.comparing(OnlineTestAttempt::getId))
                            .map(
                                a -> {
                                  Map<String, Object> mine = new LinkedHashMap<>();
                                  mine.put("status", a.getStatus());
                                  mine.put("marks_obtained", a.getMarksObtained());
                                  mine.put("submitted_at", a.getSubmittedAt());
                                  return mine;
                                })
                            .orElse(null));
                  }
                  return m;
                })
            .toList();
    return ApiResponseDto.success(data).withExtra("count", data.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    OnlineTest t = owned(id);
    if ("STUDENT".equals(currentUser.role()) || "PARENT".equals(currentUser.role()))
      throw new AccessDeniedException("Open the test from its test link");
    return ApiResponseDto.success(view(t, true));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> body) {
    OnlineTest t = owned(id);
    if (body.get("title") != null) t.setTitle(str(body.get("title")));
    if (body.containsKey("instructions")) t.setInstructions(str(body.get("instructions")));
    if (body.get("duration_minutes") != null)
      t.setDurationMinutes(num(body.get("duration_minutes"), "duration_minutes"));
    if (body.get("standard_id") != null)
      t.setStandardId(num(body.get("standard_id"), "standard_id"));
    if (body.get("subject_id") != null) t.setSubjectId(num(body.get("subject_id"), "subject_id"));
    if (body.get("questions") instanceof List<?> list) {
      if (!"DRAFT".equals(t.getStatus()))
        throw new IllegalArgumentException(
            "Questions can only be edited while the test is in DRAFT status");
      List<Map<String, Object>> qs = questionPayload(list);
      validate(qs);
      replaceQuestions(t, qs);
      t.setTotalMarks(total(qs));
    }
    t.setUpdatedAt(Instant.now());
    tests.save(t);
    return ApiResponseDto.success("Online test updated successfully", view(t, true));
  }

  @Transactional
  public ApiResponseDto<?> status(Integer id, Map<String, Object> body) {
    OnlineTest t = owned(id);
    String status = str(body.get("status")).toUpperCase(Locale.ROOT);
    if (!Set.of("DRAFT", "ACTIVE", "CLOSED").contains(status))
      throw new IllegalArgumentException("Invalid test status");
    t.setStatus(status);
    t.setUpdatedAt(Instant.now());
    tests.save(t);
    return ApiResponseDto.success("Online test status updated", view(t, false));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    OnlineTest t = owned(id);
    List<OnlineTestQuestion> qs = questions.findAllByTestIdOrderByOrderIndex(id);
    qs.forEach(q -> options.deleteAll(options.findAllByQuestionIdOrderByOrderIndex(q.getId())));
    questions.deleteAll(qs);
    tests.delete(t);
    return ApiResponseDto.success("Online test deleted successfully", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> results(Integer id, Map<String, String> query) {
    OnlineTest t = owned(id);
    String role = currentUser.role();
    Set<Integer> familyIds = null;
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      if (!Set.of("ACTIVE", "CLOSED").contains(t.getStatus()))
        throw new IllegalArgumentException("Online test not found");
      User u = currentUser.requireUser(currentUser.userId());
      List<Student> family =
          "STUDENT".equals(role)
              ? students
                  .findFirstByOrganization_IdAndEmailIgnoreCase(
                      currentUser.organizationId(), u.getEmail())
                  .map(List::of)
                  .orElse(List.of())
              : students.findAllByOrganization_IdAndParentEmailIgnoreCase(
                  currentUser.organizationId(), u.getEmail());
      familyIds = new HashSet<>();
      for (Student child : family) familyIds.add(child.getId());
      if (query.get("student_id") != null)
        familyIds.retainAll(Set.of(Integer.valueOf(query.get("student_id"))));
    }
    List<Map<String, Object>> attemptRows = new ArrayList<>();
    for (OnlineTestAttempt a : attempts.findAllByTestId(id)) {
      if (a.getStudentId() == null || familyIds != null && !familyIds.contains(a.getStudentId()))
        continue;
      Student s =
          students
              .findByIdAndOrganization_Id(a.getStudentId(), currentUser.organizationId())
              .orElse(null);
      if (s == null) continue;
      Map<String, Object> student = new LinkedHashMap<>();
      student.put("id", s.getId());
      student.put("first_name", s.getFirstName());
      student.put("last_name", s.getLastName());
      student.put("roll_number", s.getRollNumber());
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", a.getId());
      m.put("student_id", s.getId());
      m.put("Student", student);
      m.put("status", a.getStatus());
      m.put("marks_obtained", a.getMarksObtained());
      m.put("submitted_at", a.getSubmittedAt());
      m.put(
          "OnlineTestAnswers",
          answers.findAllByAttemptId(a.getId()).stream()
              .map(
                  ans -> {
                    Map<String, Object> answer = new LinkedHashMap<>();
                    answer.put("id", ans.getId());
                    answer.put("question_id", ans.getQuestionId());
                    answer.put("selected_option_id", ans.getSelectedOptionId());
                    answer.put("is_correct", ans.isCorrect());
                    answer.put("marks_awarded", ans.getMarksAwarded());
                    return answer;
                  })
              .toList());
      attemptRows.add(m);
    }
    Map<String, Object> data = Map.of("test", view(t, true), "attempts", attemptRows);
    return ApiResponseDto.success(data).withExtra("count", attemptRows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> questionBank(Map<String, String> query) {
    int org = currentUser.organizationId();
    if (!query.containsKey("subject_id"))
      throw new IllegalArgumentException("subject_id is required");
    int sid = Integer.valueOf(query.get("subject_id"));
    Subject subject =
        subjects
            .findByIdAndOrganization_Id(sid, org)
            .orElseThrow(() -> new IllegalArgumentException("Subject not found"));
    String search = query.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
    Set<String> seen = new HashSet<>();
    List<Map<String, Object>> out = new ArrayList<>();
    for (OnlineTest t : tests.findAllByOrganizationIdOrderByCreatedAtDesc(org)) {
      Subject source = subjects.findByIdAndOrganization_Id(t.getSubjectId(), org).orElse(null);
      if (source == null
          || !source.getName().trim().equalsIgnoreCase(subject.getName().trim())
          || Objects.equals(t.getId(), parse(query.get("exclude_test_id")))) continue;
      for (OnlineTestQuestion q : questions.findAllByTestIdOrderByOrderIndex(t.getId())) {
        String key = q.getQuestionText().trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty() || !key.contains(search) || !seen.add(key)) continue;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("question_text", q.getQuestionText());
        m.put("marks", q.getMarks());
        m.put("explanation", q.getExplanation());
        m.put(
            "options",
            options.findAllByQuestionIdOrderByOrderIndex(q.getId()).stream()
                .map(this::optionView)
                .toList());
        m.put("test_id", t.getId());
        m.put("test_title", t.getTitle());
        m.put("standard_id", t.getStandardId());
        out.add(m);
      }
    }
    return ApiResponseDto.success(out).withExtra("count", out.size());
  }

  private OnlineTest owned(int id) {
    return tests
        .findByIdAndOrganizationId(id, currentUser.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Online test not found"));
  }

  private int year(User user) {
    if (user.getOrganization().getCurrentAcademicYear() == null)
      throw new IllegalArgumentException("Academic year not configured for this organization");
    return user.getOrganization().getCurrentAcademicYear().getId();
  }

  private Map<String, Object> view(OnlineTest t, boolean full) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", t.getId());
    m.put("organization_id", t.getOrganizationId());
    m.put("academic_year_id", t.getAcademicYearId());
    m.put("standard_id", t.getStandardId());
    m.put("subject_id", t.getSubjectId());
    m.put("teacher_id", t.getTeacherId());
    m.put("title", t.getTitle());
    m.put("instructions", t.getInstructions());
    m.put("duration_minutes", t.getDurationMinutes());
    m.put("total_marks", t.getTotalMarks());
    m.put("status", t.getStatus());
    m.put("public_token", t.getPublicToken());
    m.put("created_at", t.getCreatedAt());
    m.put("updated_at", t.getUpdatedAt());
    subjects
        .findByIdAndOrganization_Id(t.getSubjectId(), t.getOrganizationId())
        .ifPresent(s -> m.put("Subject", Map.of("id", s.getId(), "name", s.getName())));
    if (full)
      m.put(
          "OnlineTestQuestions",
          questions.findAllByTestIdOrderByOrderIndex(t.getId()).stream()
              .map(
                  q -> {
                    Map<String, Object> x = new LinkedHashMap<>();
                    x.put("id", q.getId());
                    x.put("test_id", q.getTestId());
                    x.put("question_text", q.getQuestionText());
                    x.put("marks", q.getMarks());
                    x.put("explanation", q.getExplanation());
                    x.put("order_index", q.getOrderIndex());
                    x.put(
                        "OnlineTestOptions",
                        options.findAllByQuestionIdOrderByOrderIndex(q.getId()).stream()
                            .map(this::optionView)
                            .toList());
                    return x;
                  })
              .toList());
    return m;
  }

  private Map<String, Object> optionView(OnlineTestOption o) {
    return Map.of(
        "id",
        o.getId(),
        "option_text",
        o.getOptionText(),
        "is_correct",
        o.isCorrect(),
        "order_index",
        o.getOrderIndex());
  }

  private void replaceQuestions(OnlineTest t, List<Map<String, Object>> qs) {
    for (OnlineTestQuestion old : questions.findAllByTestIdOrderByOrderIndex(t.getId())) {
      options.deleteAll(options.findAllByQuestionIdOrderByOrderIndex(old.getId()));
      questions.delete(old);
    }
    for (int i = 0; i < qs.size(); i++) {
      Map<String, Object> q = qs.get(i);
      OnlineTestQuestion oq = new OnlineTestQuestion();
      oq.setTestId(t.getId());
      oq.setQuestionText(str(q.get("question_text")));
      oq.setMarks(q.get("marks") == null ? 1 : num(q.get("marks"), "marks"));
      oq.setExplanation(str(q.get("explanation")));
      oq.setOrderIndex(i);
      oq.setCreatedAt(Instant.now());
      oq.setUpdatedAt(Instant.now());
      questions.save(oq);
      List<?> ops = (List<?>) q.get("options");
      for (int j = 0; j < ops.size(); j++) {
        Map<?, ?> x = (Map<?, ?>) ops.get(j);
        OnlineTestOption o = new OnlineTestOption();
        o.setQuestionId(oq.getId());
        o.setOptionText(str(x.get("option_text")));
        o.setCorrect(Boolean.TRUE.equals(x.get("is_correct")));
        o.setOrderIndex(j);
        o.setCreatedAt(Instant.now());
        o.setUpdatedAt(Instant.now());
        options.save(o);
      }
    }
  }

  private List<Map<String, Object>> questionPayload(Object raw) {
    if (!(raw instanceof List<?> list) || list.isEmpty())
      throw new IllegalArgumentException("At least one question is required");
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object obj : list) {
      if (!(obj instanceof Map<?, ?> map)) throw new IllegalArgumentException("Invalid question");
      Map<String, Object> q = new HashMap<>();
      map.forEach((k, v) -> q.put(String.valueOf(k), v));
      out.add(q);
    }
    return out;
  }

  private void validate(List<Map<String, Object>> qs) {
    for (int i = 0; i < qs.size(); i++) {
      Object raw = qs.get(i).get("options");
      if (str(qs.get(i).get("question_text")) == null
          || !(raw instanceof List<?> ops)
          || ops.size() < 2)
        throw new IllegalArgumentException(
            "Question " + (i + 1) + " needs question_text and at least 2 options");
      if (ops.stream()
          .noneMatch(o -> o instanceof Map<?, ?> m && Boolean.TRUE.equals(m.get("is_correct"))))
        throw new IllegalArgumentException(
            "Question " + (i + 1) + " must have at least one correct option");
    }
  }

  private int total(List<Map<String, Object>> qs) {
    return qs.stream()
        .mapToInt(q -> q.get("marks") == null ? 1 : num(q.get("marks"), "marks"))
        .sum();
  }

  private int num(Object o, String name) {
    try {
      return Integer.parseInt(String.valueOf(o));
    } catch (Exception e) {
      throw new IllegalArgumentException(name + " is required and must be numeric");
    }
  }

  private Integer parse(String s) {
    try {
      return s == null ? null : Integer.valueOf(s);
    } catch (Exception e) {
      return null;
    }
  }

  private String str(Object o) {
    return o == null || String.valueOf(o).isBlank() ? null : String.valueOf(o).trim();
  }
}
