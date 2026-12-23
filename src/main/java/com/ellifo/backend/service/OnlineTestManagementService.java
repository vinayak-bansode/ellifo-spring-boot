package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.OnlineTestListQueryDto;
import com.ellifo.backend.dto.OnlineTestQuestionBankQueryDto;
import com.ellifo.backend.dto.OnlineTestQuestionBankItemDto;
import com.ellifo.backend.dto.OnlineTestQuestionBankOptionDto;
import com.ellifo.backend.dto.OnlineTestResultsQueryDto;
import com.ellifo.backend.dto.OnlineTestRequestDto;
import com.ellifo.backend.dto.OnlineTestQuestionRequestDto;
import com.ellifo.backend.dto.OnlineTestStatusRequestDto;
import com.ellifo.backend.constants.OnlineTestStatus;
import com.ellifo.backend.constants.OnlineTestAttemptStatus;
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
  public ApiResponseDto<?> create(OnlineTestRequestDto body) {
    int org = currentUser.organizationId();
    User actor = currentUser.requireUser(currentUser.userId());
    int year = resolveAcademicYearId(actor);
    int standard = body.getStandardId(), subject = body.getSubjectId();
    String title = java.util.Objects.toString(body.getTitle(), null);
    List<OnlineTestQuestionRequestDto> qs = questionPayload(body.getQuestions());
    validateQuestions(qs);
    if (subjects.findByIdAndOrganization_Id(subject, org).isEmpty())
      throw new IllegalArgumentException("Subject not found");
    OnlineTest t = new OnlineTest();
    t.setOrganizationId(org);
    t.setAcademicYearId(year);
    t.setStandardId(standard);
    t.setSubjectId(subject);
    t.setTeacherId(actor.getId());
    t.setTitle(title);
    t.setInstructions(java.util.Objects.toString(body.getInstructions(), null));
    t.setDurationMinutes(body.getDurationMinutes() == null ? 30 : body.getDurationMinutes());
    t.setTotalMarks(total(qs));
    t.setStatus(OnlineTestStatus.DRAFT);
    t.setPublicToken(UUID.randomUUID().toString());
    t.setCreatedAt(Instant.now());
    t.setUpdatedAt(Instant.now());
    tests.save(t);
    replaceQuestions(t, qs);
    return ApiResponseDto.success("Online test created successfully", toOnlineTestResponse(t, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(OnlineTestListQueryDto query) {
    int org = currentUser.organizationId();
    String role = currentUser.role();
    String statusValue = query.getStatus();
    List<OnlineTest> rows = tests.findFilteredByOrganization(
        org, query.getStandardId(), query.getSubjectId(),
        statusValue == null || statusValue.isBlank() || "ALL".equalsIgnoreCase(statusValue)
            ? null : OnlineTestStatus.valueOf(statusValue.toUpperCase(Locale.ROOT)));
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
      if (query.getStudentId() != null)
        family =
            family.stream()
                .filter(s -> s.getId().equals(query.getStudentId()))
                .toList();
      rows = visibleFamilyTests(rows, family, org);
    }
    List<Map<String, Object>> data = onlineTestListViews(rows, org, family);
    return ApiResponseDto.success(data).withExtra("count", data.size());
  }

  private List<OnlineTest> visibleFamilyTests(List<OnlineTest> rows, List<Student> family, int org) {
    Set<Integer> standards = new HashSet<>();
    Integer year = currentUser.academicYearId();
    if (year != null && !family.isEmpty())
      studentStandards.findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
              family.stream().map(Student::getId).toList(), org, year)
          .forEach(mapping -> standards.add(mapping.getStandard().getId()));
    Set<String> visibleStatuses = Set.of(OnlineTestStatus.ACTIVE.name(), OnlineTestStatus.CLOSED.name());
    return rows.stream().filter(test -> standards.contains(test.getStandardId())
        && visibleStatuses.contains(test.getStatus())).toList();
  }

  /** Loads list counters and family attempts in batches before shaping each test response. */
  private List<Map<String, Object>> onlineTestListViews(
      List<OnlineTest> testRows, Integer organizationId, List<Student> family) {
    if (testRows.isEmpty()) return List.of();
    List<Integer> testIds = testRows.stream().map(OnlineTest::getId).toList();
    List<Integer> subjectIds = testRows.stream().map(OnlineTest::getSubjectId).filter(Objects::nonNull).distinct().toList();
    Map<Integer, Subject> subjectsById = subjects.findAllByOrganization_IdAndIdIn(organizationId, subjectIds)
        .stream().collect(java.util.stream.Collectors.toMap(Subject::getId, subject -> subject));
    Map<Integer, Long> questionCounts = countRowsById(questions.countByTestIds(testIds));
    Map<Integer, Long> submittedCounts = family == null
        ? countRowsById(attempts.countByTestIdsAndStatus(testIds, OnlineTestAttemptStatus.SUBMITTED))
        : Map.of();
    Map<String, Long> studentCounts = family == null ? studentCountByStandard(organizationId, testRows) : Map.of();
    Map<Integer, Map<String, Object>> familyAttempts = family == null
        ? Map.of() : latestFamilyAttempts(testIds, family);
    return testRows.stream().map(test -> onlineTestListView(
        test, subjectsById.get(test.getSubjectId()), questionCounts.getOrDefault(test.getId(), 0L),
        submittedCounts.getOrDefault(test.getId(), 0L),
        studentCounts.getOrDefault(test.getAcademicYearId() + ":" + test.getStandardId(), 0L),
        family == null, familyAttempts.get(test.getId()))).toList();
  }

  private Map<Integer, Long> countRowsById(List<Object[]> rows) {
    return rows.stream().collect(java.util.stream.Collectors.toMap(
        row -> ((Number) row[0]).intValue(), row -> ((Number) row[1]).longValue()));
  }

  private Map<String, Long> studentCountByStandard(Integer organizationId, List<OnlineTest> rows) {
    List<Integer> yearIds = rows.stream().map(OnlineTest::getAcademicYearId).filter(Objects::nonNull).distinct().toList();
    List<Integer> standardIds = rows.stream().map(OnlineTest::getStandardId).filter(Objects::nonNull).distinct().toList();
    if (yearIds.isEmpty() || standardIds.isEmpty()) return Map.of();
    return studentStandards.countByOrganizationYearsAndStandards(organizationId, yearIds, standardIds)
        .stream().collect(java.util.stream.Collectors.toMap(
            row -> row[0] + ":" + row[1], row -> ((Number) row[2]).longValue()));
  }

  private Map<Integer, Map<String, Object>> latestFamilyAttempts(
      List<Integer> testIds, List<Student> family) {
    if (family.isEmpty()) return Map.of();
    Map<Integer, OnlineTestAttempt> latest = new HashMap<>();
    attempts.findAllByTestIdInAndStudentIdIn(
            testIds, family.stream().map(Student::getId).toList())
        .forEach(attempt -> latest.merge(attempt.getTestId(), attempt,
            (current, candidate) -> current.getId() >= candidate.getId() ? current : candidate));
    return latest.entrySet().stream().collect(java.util.stream.Collectors.toMap(
        Map.Entry::getKey, entry -> attemptSummary(entry.getValue())));
  }

  private Map<String, Object> attemptSummary(OnlineTestAttempt attempt) {
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("status", attempt.getStatus());
    summary.put("marks_obtained", attempt.getMarksObtained());
    summary.put("submitted_at", attempt.getSubmittedAt());
    return summary;
  }

  private Map<String, Object> onlineTestListView(
      OnlineTest test,
      Subject subject,
      long questionCount,
      long submittedCount,
      long studentCount,
      boolean staffView,
      Map<String, Object> familyAttempt) {
    Map<String, Object> result = toOnlineTestResponse(test, false, subject);
    result.put("question_count", questionCount);
    if (staffView) {
      result.put("submitted_count", submittedCount);
      result.put("total_students", studentCount);
    } else {
      result.put("my_attempt", familyAttempt);
    }
    return result;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    OnlineTest t = owned(id);
    if ("STUDENT".equals(currentUser.role()) || "PARENT".equals(currentUser.role()))
      throw new AccessDeniedException("Open the test from its test link");
    return ApiResponseDto.success(toOnlineTestResponse(t, true));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, OnlineTestRequestDto body) {
    OnlineTest t = owned(id);
    if (body.getTitle() != null) t.setTitle(java.util.Objects.toString(body.getTitle(), null));
    if (body.getInstructions() != null) t.setInstructions(java.util.Objects.toString(body.getInstructions(), null));
    if (body.getDurationMinutes() != null) t.setDurationMinutes(body.getDurationMinutes());
    if (body.getStandardId() != null) t.setStandardId(body.getStandardId());
    if (body.getSubjectId() != null) t.setSubjectId(body.getSubjectId());
    if (body.getQuestions() != null) {
      if (!"DRAFT".equals(t.getStatus()))
        throw new IllegalArgumentException(
            "Questions can only be edited while the test is in DRAFT status");
      List<OnlineTestQuestionRequestDto> qs = questionPayload(body.getQuestions());
      validateQuestions(qs);
      replaceQuestions(t, qs);
      t.setTotalMarks(total(qs));
    }
    t.setUpdatedAt(Instant.now());
    tests.save(t);
    return ApiResponseDto.success("Online test updated successfully", toOnlineTestResponse(t, true));
  }

  @Transactional
  public ApiResponseDto<?> status(Integer id, OnlineTestStatusRequestDto body) {
    OnlineTest t = owned(id);
    t.setStatus(body.getStatus());
    t.setUpdatedAt(Instant.now());
    tests.save(t);
    return ApiResponseDto.success("Online test status updated", toOnlineTestResponse(t, false));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    OnlineTest t = owned(id);
    List<OnlineTestQuestion> qs = questions.findAllByTestIdOrderByOrderIndex(id);
    List<Integer> questionIds = qs.stream().map(OnlineTestQuestion::getId).toList();
    if (!questionIds.isEmpty()) options.deleteAllByQuestionIdIn(questionIds);
    questions.deleteAll(qs);
    tests.delete(t);
    return ApiResponseDto.success("Online test deleted successfully", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> results(Integer id, OnlineTestResultsQueryDto query) {
    OnlineTest t = owned(id);
    String role = currentUser.role();
    Set<Integer> familyIds = null;
    if ("STUDENT".equals(role) || "PARENT".equals(role)) {
      if (!Set.of(
              OnlineTestStatus.ACTIVE.name(), OnlineTestStatus.CLOSED.name())
          .contains(t.getStatus()))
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
      if (query.getStudentId() != null) familyIds.retainAll(Set.of(query.getStudentId()));
    }
    Set<Integer> allowedFamilyIds = familyIds;
    List<OnlineTestAttempt> scopedAttempts = attempts.findAllByTestId(id).stream()
        .filter(a -> a.getStudentId() != null && (allowedFamilyIds == null || allowedFamilyIds.contains(a.getStudentId())))
        .toList();
    Map<Integer, Student> studentById = students.findAllByOrganization_IdAndIdIn(
        currentUser.organizationId(), scopedAttempts.stream().map(OnlineTestAttempt::getStudentId).distinct().toList())
        .stream().collect(java.util.stream.Collectors.toMap(Student::getId, s -> s));
    Map<Integer, List<OnlineTestAnswer>> answersByAttempt = answers.findAllByAttemptIdIn(
        scopedAttempts.stream().map(OnlineTestAttempt::getId).toList()).stream()
        .collect(java.util.stream.Collectors.groupingBy(OnlineTestAnswer::getAttemptId));
    List<Map<String, Object>> attemptRows = new ArrayList<>();
    for (OnlineTestAttempt a : scopedAttempts) {
      if (a.getStudentId() == null || familyIds != null && !familyIds.contains(a.getStudentId()))
        continue;
      Student s = studentById.get(a.getStudentId());
      if (s == null) continue;
      attemptRows.add(attemptResultView(a, s, answersByAttempt.getOrDefault(a.getId(), List.of())));
    }
    Map<String, Object> data = Map.of("test", toOnlineTestResponse(t, true), "attempts", attemptRows);
    return ApiResponseDto.success(data).withExtra("count", attemptRows.size());
  }

  /** Shapes one preloaded attempt and its answers into the established API response contract. */
  private Map<String, Object> attemptResultView(
      OnlineTestAttempt attempt, Student student, List<OnlineTestAnswer> attemptAnswers) {
    Map<String, Object> studentData = new LinkedHashMap<>();
    studentData.put("id", student.getId());
    studentData.put("first_name", student.getFirstName());
    studentData.put("last_name", student.getLastName());
    studentData.put("roll_number", student.getRollNumber());
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", attempt.getId());
    result.put("student_id", student.getId());
    result.put("Student", studentData);
    result.put("status", attempt.getStatus());
    result.put("marks_obtained", attempt.getMarksObtained());
    result.put("submitted_at", attempt.getSubmittedAt());
    result.put("OnlineTestAnswers", attemptAnswers.stream().map(this::answerResultView).toList());
    return result;
  }

  private Map<String, Object> answerResultView(OnlineTestAnswer answer) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", answer.getId());
    result.put("question_id", answer.getQuestionId());
    result.put("selected_option_id", answer.getSelectedOptionId());
    result.put("is_correct", answer.isCorrect());
    result.put("marks_awarded", answer.getMarksAwarded());
    return result;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<OnlineTestQuestionBankItemDto>> questionBank(OnlineTestQuestionBankQueryDto query) {
    int org = currentUser.organizationId();
    if (query.getSubjectId() == null)
      throw new IllegalArgumentException("subject_id is required");
    Subject subject =
        subjects
            .findByIdAndOrganization_Id(query.getSubjectId(), org)
            .orElseThrow(() -> new IllegalArgumentException("Subject not found"));
    String search = Objects.requireNonNullElse(query.getSearch(), "").trim().toLowerCase(Locale.ROOT);
    List<OnlineTest> testRows = tests.findAllByOrganizationIdOrderByCreatedAtDesc(org).stream()
        .filter(t -> !Objects.equals(t.getId(), query.getExcludeTestId())).toList();
    Map<Integer, Subject> subjectById = subjects.findAllByOrganization_IdAndIdIn(org,
        testRows.stream().map(OnlineTest::getSubjectId).filter(Objects::nonNull).distinct().toList())
        .stream().collect(java.util.stream.Collectors.toMap(Subject::getId, subjectRow -> subjectRow));
    List<Integer> testIds = testRows.stream().map(OnlineTest::getId).toList();
    List<OnlineTestQuestion> questionRows = questions.findAllByTestIdIn(testIds);
    Map<Integer, List<OnlineTestQuestion>> questionsByTest = questionRows.stream()
        .collect(java.util.stream.Collectors.groupingBy(OnlineTestQuestion::getTestId));
    Map<Integer, List<OnlineTestOption>> optionsByQuestion = options.findAllByQuestionIdIn(
        questionRows.stream().map(OnlineTestQuestion::getId).toList()).stream()
        .collect(java.util.stream.Collectors.groupingBy(OnlineTestOption::getQuestionId));
    List<OnlineTestQuestionBankItemDto> out = collectQuestionBankItems(
        testRows, subjectById, questionsByTest, optionsByQuestion, subject, search);
    return ApiResponseDto.success(out).withExtra("count", out.size());
  }

  private List<OnlineTestQuestionBankItemDto> collectQuestionBankItems(
      List<OnlineTest> testRows,
      Map<Integer, Subject> subjectById,
      Map<Integer, List<OnlineTestQuestion>> questionsByTest,
      Map<Integer, List<OnlineTestOption>> optionsByQuestion,
      Subject requestedSubject,
      String search) {
    Set<String> seen = new HashSet<>();
    List<OnlineTestQuestionBankItemDto> out = new ArrayList<>();
    for (OnlineTest t : testRows) {
      Subject source = subjectById.get(t.getSubjectId());
      if (source == null
          || !source.getName().trim().equalsIgnoreCase(requestedSubject.getName().trim())
          ) continue;
      for (OnlineTestQuestion q : questionsByTest.getOrDefault(t.getId(), List.of()).stream()
          .sorted(Comparator.comparing(OnlineTestQuestion::getOrderIndex)).toList()) {
        String key = q.getQuestionText().trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty() || !key.contains(search) || !seen.add(key)) continue;
        List<OnlineTestQuestionBankOptionDto> optionItems = optionsByQuestion
            .getOrDefault(q.getId(), List.of()).stream()
            .sorted(Comparator.comparing(OnlineTestOption::getOrderIndex))
            .map(this::questionBankOption)
            .toList();
        out.add(new OnlineTestQuestionBankItemDto(
            q.getId(), q.getQuestionText(), q.getMarks(), q.getExplanation(), optionItems,
            t.getId(), t.getTitle(), t.getStandardId()));
      }
    }
    return out;
  }

  private OnlineTestQuestionBankOptionDto questionBankOption(OnlineTestOption option) {
    return new OnlineTestQuestionBankOptionDto(
        option.getId(), option.getOptionText(), option.isCorrect(), option.getOrderIndex());
  }

  private OnlineTest owned(int id) {
    return tests
        .findByIdAndOrganizationId(id, currentUser.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Online test not found"));
  }

  private int resolveAcademicYearId(User user) {
    Integer academicYearId = currentUser.academicYearId();
    if (academicYearId == null)
      throw new IllegalArgumentException("Academic year not configured for this organization");
    return academicYearId;
  }

  private Map<String, Object> toOnlineTestResponse(OnlineTest t, boolean full) {
    Subject subject = subjects.findByIdAndOrganization_Id(t.getSubjectId(), t.getOrganizationId())
        .orElse(null);
    return toOnlineTestResponse(t, full, subject);
  }

  private Map<String, Object> toOnlineTestResponse(OnlineTest t, boolean full, Subject subject) {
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
    if (subject != null) m.put("Subject", Map.of("id", subject.getId(), "name", subject.getName()));
    if (full) m.put("OnlineTestQuestions", fullQuestionViews(t.getId()));
    return m;
  }

  /** Loads a test's questions and options in two queries, then groups options in memory. */
  private List<Map<String, Object>> fullQuestionViews(Integer testId) {
    List<OnlineTestQuestion> testQuestions = questions.findAllByTestIdOrderByOrderIndex(testId);
    if (testQuestions.isEmpty()) return List.of();
    Map<Integer, List<OnlineTestOption>> optionsByQuestion = options.findAllByQuestionIdIn(
            testQuestions.stream().map(OnlineTestQuestion::getId).toList())
        .stream().collect(java.util.stream.Collectors.groupingBy(OnlineTestOption::getQuestionId));
    return testQuestions.stream().map(question -> questionView(
        question, optionsByQuestion.getOrDefault(question.getId(), List.of()))).toList();
  }

  private Map<String, Object> questionView(
      OnlineTestQuestion question, List<OnlineTestOption> questionOptions) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", question.getId());
    view.put("test_id", question.getTestId());
    view.put("question_text", question.getQuestionText());
    view.put("marks", question.getMarks());
    view.put("explanation", question.getExplanation());
    view.put("order_index", question.getOrderIndex());
    view.put("OnlineTestOptions", questionOptions.stream()
        .sorted(Comparator.comparing(OnlineTestOption::getOrderIndex))
        .map(this::optionView).toList());
    return view;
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

  private void replaceQuestions(OnlineTest t, List<OnlineTestQuestionRequestDto> qs) {
    List<OnlineTestQuestion> old = questions.findAllByTestIdOrderByOrderIndex(t.getId());
    List<Integer> oldIds = old.stream().map(OnlineTestQuestion::getId).toList();
    if (!oldIds.isEmpty()) {
      options.deleteAll(options.findAllByQuestionIdIn(oldIds));
      questions.deleteAll(old);
    }
    List<OnlineTestQuestion> newQuestions = new ArrayList<>();
    for (int i = 0; i < qs.size(); i++) {
      OnlineTestQuestionRequestDto q = qs.get(i);
      OnlineTestQuestion oq = new OnlineTestQuestion();
      oq.setTestId(t.getId());
      oq.setQuestionText(java.util.Objects.toString(q.getQuestionText(), null));
      oq.setMarks(q.getMarks() == null ? 1 : q.getMarks());
      oq.setExplanation(java.util.Objects.toString(q.getExplanation(), null));
      oq.setOrderIndex(i);
      oq.setCreatedAt(Instant.now());
      oq.setUpdatedAt(Instant.now());
      newQuestions.add(oq);
    }
    newQuestions = questions.saveAll(newQuestions);
    List<OnlineTestOption> newOptions = new ArrayList<>();
    for (int i = 0; i < qs.size(); i++) {
      OnlineTestQuestionRequestDto q = qs.get(i);
      List<com.ellifo.backend.dto.OnlineTestOptionRequestDto> ops = q.getOptions();
      for (int j = 0; j < ops.size(); j++) {
        var x = ops.get(j);
        OnlineTestOption o = new OnlineTestOption();
        o.setQuestionId(newQuestions.get(i).getId());
        o.setOptionText(java.util.Objects.toString(x.getOptionText(), null));
        o.setCorrect(Boolean.TRUE.equals(x.getCorrect()));
        o.setOrderIndex(j);
        o.setCreatedAt(Instant.now());
        o.setUpdatedAt(Instant.now());
        newOptions.add(o);
      }
    }
    options.saveAll(newOptions);
  }

  private List<OnlineTestQuestionRequestDto> questionPayload(List<OnlineTestQuestionRequestDto> list) {
    return list;
  }

  private void validateQuestions(List<OnlineTestQuestionRequestDto> qs) {
    for (int i = 0; i < qs.size(); i++) {
      List<com.ellifo.backend.dto.OnlineTestOptionRequestDto> ops = qs.get(i).getOptions();
      if (ops.stream().noneMatch(o -> Boolean.TRUE.equals(o.getCorrect())))
        throw new IllegalArgumentException(
            "Question " + (i + 1) + " must have at least one correct option");
    }
  }

  private int total(List<OnlineTestQuestionRequestDto> qs) {
    return qs.stream()
        .mapToInt(q -> q.getMarks() == null ? 1 : q.getMarks())
        .sum();
  }

}
