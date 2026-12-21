package com.ellifo.backend.service;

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
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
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
    Map<String, Object> organization =
        organizations
            .findById(test.getOrganizationId())
            .map(
                org ->
                    Map.<String, Object>of(
                        "name",
                        org.getName(),
                        "logo_url",
                        org.getLogoUrl() == null ? "" : org.getLogoUrl()))
            .orElse(Map.of());
    List<Map<String, Object>> questionData =
        questions.findAllByTestIdOrderByOrderIndex(test.getId()).stream()
            .map(this::questionMap)
            .toList();
    Optional<Student> student = student(authentication);
    boolean alreadyAttempted =
        student
            .flatMap(s -> attempts.findByTestIdAndStudentId(test.getId(), s.getId()))
            .map(attempt -> !IN_PROGRESS.equals(attempt.getStatus()))
            .orElse(false);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("organization", organization);
    data.put(
        "test",
        Map.of(
            "id",
            test.getId(),
            "title",
            test.getTitle(),
            "instructions",
            test.getInstructions() == null ? "" : test.getInstructions(),
            "duration_minutes",
            test.getDurationMinutes(),
            "total_marks",
            test.getTotalMarks()));
    data.put("questions", questionData);
    data.put("already_attempted", alreadyAttempted);
    return ApiResponseDto.success(data);
  }

  @Transactional
  public ApiResponseDto<?> start(
      String token, Map<String, Object> body, Authentication authentication) {
    OnlineTest test = activeTest(token);
    Optional<Student> student = student(authentication);
    OnlineTestAttempt attempt;
    if (student.isPresent()) {
      Student candidate = student.get();
      attempt =
          attempts
              .findByTestIdAndStudentId(test.getId(), candidate.getId())
              .orElseGet(
                  () -> {
                    OnlineTestAttempt created = new OnlineTestAttempt();
                    created.setTestId(test.getId());
                    created.setStudentId(candidate.getId());
                    created.setTotalMarks(test.getTotalMarks());
                    created.setStartedAt(Instant.now());
                    return attempts.save(created);
                  });
    } else {
      String firstName = text(body.get("first_name"));
      String lastName = text(body.get("last_name"));
      String email = text(body.get("email"));
      String phone = text(body.get("phone"));
      if (firstName == null || lastName == null || email == null || phone == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "first_name, last_name, email and phone are required to take this test.");
      }
      attempt =
          attempts
              .findByTestIdAndGuestEmailIgnoreCase(test.getId(), email)
              .orElseGet(
                  () -> {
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
    if ("SUBMITTED".equals(attempt.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "You have already submitted this test.");
    }
    Instant deadline = deadline(attempt, test);
    if (Instant.now().isAfter(deadline)) {
      attempt.setStatus("EXPIRED");
      attempts.save(attempt);
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Your time for this test has expired.");
    }
    return ApiResponseDto.success(
        Map.of(
            "attempt_id",
            attempt.getId(),
            "started_at",
            attempt.getStartedAt(),
            "deadline",
            deadline));
  }

  @Transactional
  public ApiResponseDto<?> submit(String token, Integer attemptId, Map<String, Object> body) {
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
    Map<Integer, Integer> selectedByQuestion = selectedOptions(body.get("answers"));
    List<OnlineTestAnswer> graded = new ArrayList<>();
    BigDecimal total = BigDecimal.ZERO;
    for (OnlineTestQuestion question : questions.findAllByTestIdOrderByOrderIndex(test.getId())) {
      Integer optionId = selectedByQuestion.get(question.getId());
      OnlineTestOption option =
          optionId == null
              ? null
              : options
                  .findById(optionId)
                  .filter(candidate -> candidate.getQuestionId().equals(question.getId()))
                  .orElse(null);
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
    attempt.setStatus(late ? "EXPIRED" : "SUBMITTED");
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
        .findByPublicTokenAndStatus(token, "ACTIVE")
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

  private Map<String, Object> questionMap(OnlineTestQuestion question) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", question.getId());
    row.put("question_text", question.getQuestionText());
    row.put("marks", question.getMarks());
    row.put("order_index", question.getOrderIndex());
    row.put(
        "OnlineTestOptions",
        options.findAllByQuestionIdOrderByOrderIndex(question.getId()).stream()
            .map(
                option ->
                    Map.of(
                        "id",
                        option.getId(),
                        "option_text",
                        option.getOptionText(),
                        "order_index",
                        option.getOrderIndex()))
            .toList());
    return row;
  }

  private Map<Integer, Integer> selectedOptions(Object rawAnswers) {
    Map<Integer, Integer> result = new LinkedHashMap<>();
    if (!(rawAnswers instanceof List<?> entries)) return result;
    for (Object item : entries) {
      if (!(item instanceof Map<?, ?> answer)) continue;
      Integer questionId = integer(first(answer, "question_id", "questionId", "id"));
      Integer optionId =
          integer(first(answer, "selected_option_id", "selectedOptionId", "option_id"));
      if (questionId != null && optionId != null) result.put(questionId, optionId);
    }
    return result;
  }

  private Object first(Map<?, ?> values, String... names) {
    for (String name : names) if (values.get(name) != null) return values.get(name);
    return null;
  }

  private Integer integer(Object value) {
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  private String text(Object value) {
    if (value == null || value.toString().isBlank()) return null;
    return value.toString().trim();
  }
}
