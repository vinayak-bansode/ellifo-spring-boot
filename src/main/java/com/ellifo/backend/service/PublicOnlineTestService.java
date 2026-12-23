package com.ellifo.backend.service;

import com.ellifo.backend.constants.OnlineTestAttemptStatus;
import com.ellifo.backend.constants.OnlineTestStatus;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.OnlineTest;
import com.ellifo.backend.entity.OnlineTestAnswer;
import com.ellifo.backend.entity.OnlineTestAttempt;
import com.ellifo.backend.entity.OnlineTestOption;
import com.ellifo.backend.entity.OnlineTestQuestion;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OnlineTestAnswerRepository;
import com.ellifo.backend.repository.OnlineTestAttemptRepository;
import com.ellifo.backend.repository.OnlineTestOptionRepository;
import com.ellifo.backend.repository.OnlineTestQuestionRepository;
import com.ellifo.backend.repository.OnlineTestRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import com.ellifo.backend.dto.OnlineTestStartRequestDto;
import com.ellifo.backend.dto.OnlineTestSubmissionRequestDto;
import com.ellifo.backend.dto.PublicOnlineTestResponseDto;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PublicOnlineTestService {
  private static final String IN_PROGRESS = "IN_PROGRESS";
  private final OnlineTestRepository tests;
  private final OnlineTestQuestionRepository questions;
  private final OnlineTestOptionRepository options;
  private final OnlineTestAttemptRepository attempts;
  private final OnlineTestAnswerRepository answers;
  private final OrganizationRepository organizations;
  private final StudentRepository students;
  private final UserRepository users;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> getTest(String token, Authentication authentication) {
    OnlineTest test = activeTest(token);
    PublicOnlineTestResponseDto.Organization organization =
        organizations
            .findById(test.getOrganizationId())
            .map(
                org ->
                    new PublicOnlineTestResponseDto.Organization(
                        org.getName(), org.getLogoUrl() == null ? "" : org.getLogoUrl()))
            .orElse(new PublicOnlineTestResponseDto.Organization(null, ""));
    List<PublicOnlineTestResponseDto.Question> questionData = publicQuestions(test.getId());
    Optional<Student> student = student(authentication);
    boolean alreadyAttempted =
        student
            .flatMap(s -> attempts.findByTestIdAndStudentId(test.getId(), s.getId()))
            .map(attempt -> !IN_PROGRESS.equals(attempt.getStatus()))
            .orElse(false);
    PublicOnlineTestResponseDto data =
        new PublicOnlineTestResponseDto(
            organization,
            new PublicOnlineTestResponseDto.Test(
                test.getId(),
                test.getTitle(),
                test.getInstructions() == null ? "" : test.getInstructions(),
                test.getDurationMinutes(),
                test.getTotalMarks()),
            questionData,
            alreadyAttempted);
    return ApiResponseDto.success(data);
  }

  /** Loads all options for this test's questions together and groups them in display order. */
  private List<PublicOnlineTestResponseDto.Question> publicQuestions(Integer testId) {
    List<OnlineTestQuestion> testQuestions = questions.findAllByTestIdOrderByOrderIndex(testId);
    if (testQuestions.isEmpty()) return List.of();
    Map<Integer, List<PublicOnlineTestResponseDto.Option>> optionsByQuestion =
        new LinkedHashMap<>();
    options.findAllByQuestionIdIn(testQuestions.stream().map(OnlineTestQuestion::getId).toList())
        .stream()
        .sorted(java.util.Comparator.comparing(OnlineTestOption::getOrderIndex))
        .forEach(
            option ->
                optionsByQuestion
                    .computeIfAbsent(option.getQuestionId(), ignored -> new ArrayList<>())
                    .add(
                        new PublicOnlineTestResponseDto.Option(
                            option.getId(), option.getOptionText(), option.getOrderIndex())));
    return testQuestions.stream()
        .map(
            question ->
                new PublicOnlineTestResponseDto.Question(
                    question.getId(),
                    question.getQuestionText(),
                    question.getMarks(),
                    question.getOrderIndex(),
                    optionsByQuestion.getOrDefault(question.getId(), List.of())))
        .toList();
  }

  @Transactional
  public ApiResponseDto<?> start(
      String token, OnlineTestStartRequestDto body, Authentication authentication) {
    OnlineTest test = activeTest(token);
    Optional<Student> student = student(authentication);
    OnlineTestAttempt attempt = student.isPresent()
        ? studentAttempt(test, student.get())
        : guestAttempt(test, body);
    Instant deadline = validateAttemptDeadline(test, attempt);
    return attemptStartedResponse(attempt, deadline);
  }

  /** Reuses an authenticated student's attempt or creates the first attempt for this test. */
  private OnlineTestAttempt studentAttempt(OnlineTest test, Student student) {
    return attempts.findByTestIdAndStudentId(test.getId(), student.getId())
        .orElseGet(() -> {
          OnlineTestAttempt created = new OnlineTestAttempt();
          created.setTestId(test.getId());
          created.setStudentId(student.getId());
          created.setTotalMarks(test.getTotalMarks());
          created.setStartedAt(Instant.now());
          return attempts.save(created);
        });
  }

  /** Validates guest identity and reuses or creates an attempt under the guest email. */
  private OnlineTestAttempt guestAttempt(OnlineTest test, OnlineTestStartRequestDto body) {
    String firstName = body == null ? null : body.firstName();
    String lastName = body == null ? null : body.lastName();
    String email = body == null ? null : body.email();
    String phone = body == null ? null : body.phone();
    if (firstName == null || lastName == null || email == null || phone == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "first_name, last_name, email and phone are required to take this test.");
    }
    return attempts.findByTestIdAndGuestEmailIgnoreCase(test.getId(), email)
        .orElseGet(() -> {
          OnlineTestAttempt created = new OnlineTestAttempt();
          created.setTestId(test.getId());
          created.setGuestFirstName(firstName);
          created.setGuestLastName(lastName);
          created.setGuestEmail(email);
          created.setGuestPhone(phone);
          created.setTotalMarks(test.getTotalMarks());
          created.setStartedAt(Instant.now());
          return attempts.save(created);
        });
  }

  /** Rejects submitted or expired attempts and persists the expiry state when time has elapsed. */
  private Instant validateAttemptDeadline(OnlineTest test, OnlineTestAttempt attempt) {
    if ("SUBMITTED".equals(attempt.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "You have already submitted this test.");
    }
    Instant deadline = deadline(attempt, test);
    if (Instant.now().isAfter(deadline)) {
      attempt.setStatus(OnlineTestAttemptStatus.EXPIRED);
      attempts.save(attempt);
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Your time for this test has expired.");
    }
    return deadline;
  }

  private ApiResponseDto<?> attemptStartedResponse(OnlineTestAttempt attempt, Instant deadline) {
    return ApiResponseDto.success(Map.of(
        "attempt_id", attempt.getId(),
        "started_at", attempt.getStartedAt(),
        "deadline", deadline));
  }

  @Transactional
  public ApiResponseDto<?> submit(String token, Integer attemptId, OnlineTestSubmissionRequestDto body) {
    OnlineTest test = activeTest(token);
    OnlineTestAttempt attempt =
        attempts
            .findByIdAndTestId(attemptId, test.getId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found."));
    if (!IN_PROGRESS.equals(attempt.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "This attempt has already been submitted.");
    }
    boolean late = Instant.now().isAfter(deadline(attempt, test).plusSeconds(10));
    Map<Integer, Integer> selectedByQuestion = selectedOptions(body == null ? null : body.answers());
    List<OnlineTestQuestion> testQuestions = questions.findAllByTestIdOrderByOrderIndex(test.getId());
    List<Integer> selectedOptionIds = selectedByQuestion.values().stream().filter(Objects::nonNull).distinct().toList();
    Map<Integer, OnlineTestOption> optionById = selectedOptionIds.isEmpty() ? Map.of()
        : options.findAllById(selectedOptionIds).stream()
            .collect(java.util.stream.Collectors.toMap(OnlineTestOption::getId, option -> option));
    List<OnlineTestAnswer> graded = new ArrayList<>();
    BigDecimal total = BigDecimal.ZERO;
    for (OnlineTestQuestion question : testQuestions) {
      Integer optionId = selectedByQuestion.get(question.getId());
      OnlineTestOption option = optionId == null ? null : optionById.get(optionId);
      if (option != null && !option.getQuestionId().equals(question.getId())) option = null;
      boolean correct = option != null && option.isCorrect();
      BigDecimal awarded = correct ? BigDecimal.valueOf(question.getMarks()) : BigDecimal.ZERO;
      total = total.add(awarded);
      OnlineTestAnswer answer = new OnlineTestAnswer();
      answer.setAttemptId(attempt.getId());
      answer.setQuestionId(question.getId());
      answer.setSelectedOptionId(option == null ? null : option.getId());
      answer.setCorrect(correct);
      answer.setMarksAwarded(awarded);
      graded.add(answer);
    }
    answers.saveAll(graded);
    attempt.setStatus(late ? OnlineTestAttemptStatus.EXPIRED : OnlineTestAttemptStatus.SUBMITTED);
    attempt.setSubmittedAt(Instant.now());
    attempt.setMarksObtained(total);
    attempts.save(attempt);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("status", attempt.getStatus());
    data.put("marks_obtained", total);
    data.put("total_marks", test.getTotalMarks());
    return ApiResponseDto.success(
        late ? "Submitted after time limit; graded as-is." : "Test submitted successfully.", data);
  }

  private OnlineTest activeTest(String token) {
    return tests
        .findByPublicTokenAndStatus(token, OnlineTestStatus.ACTIVE)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid or expired link."));
  }

  private Instant deadline(OnlineTestAttempt attempt, OnlineTest test) {
    return attempt.getStartedAt().plus(test.getDurationMinutes(), ChronoUnit.MINUTES);
  }

  private Optional<Student> student(Authentication authentication) {
    if (!(authentication instanceof JwtAuthenticationToken jwt)
        || !"STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"))) {
      return Optional.empty();
    }
    try {
      User user = users.findById(Integer.valueOf(jwt.getName())).orElse(null);
      if (user == null || user.getOrganization() == null) return Optional.empty();
      return students.findFirstByOrganization_IdAndEmailIgnoreCase(
          user.getOrganization().getId(), user.getEmail());
    } catch (NumberFormatException exception) {
      return Optional.empty();
    }
  }

  private Map<Integer, Integer> selectedOptions(List<OnlineTestSubmissionRequestDto.Answer> answers) {
    Map<Integer, Integer> result = new LinkedHashMap<>();
    if (answers == null) return result;
    for (var answer : answers) {
      Integer questionId = answer.questionId() == null ? answer.id() : answer.questionId();
      Integer optionId = answer.selectedOptionId() != null ? answer.selectedOptionId()
          : answer.selectedOptionIdCamel() != null ? answer.selectedOptionIdCamel() : answer.optionId();
      if (questionId != null && optionId != null) result.put(questionId, optionId);
    }
    return result;
  }

}
