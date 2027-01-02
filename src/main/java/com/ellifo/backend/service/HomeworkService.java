package com.ellifo.backend.service;

import static com.ellifo.backend.exception.ApiErrors.*;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.constants.HomeworkStatus;
import com.ellifo.backend.constants.HomeworkSubmissionStatus;
import com.ellifo.backend.constants.HomeworkSubmissionType;
import com.ellifo.backend.dto.HomeworkRequestDto;
import com.ellifo.backend.dto.HomeworkGradeRequestDto;
import com.ellifo.backend.dto.HomeworkDueDateRequestDto;
import com.ellifo.backend.dto.DriveConfigurationRequestDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.PermissionEvaluator;
import jakarta.persistence.EntityManager;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class HomeworkService {
  private final HomeworkRepository homeworks;
  private final HomeworkSubmissionRepository submissions;
  private final NotificationRepository notifications;
  private final CurrentUserService current;
  private final AcademicYearRepository years;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final UserRepository users;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final OrganizationRepository orgs;
  private final OrganizationConfigurationRepository configs;
  private final EntityManager entityManager;
  private final TeacherStandardSubjectRepository teacherAssignments;
  private final PermissionEvaluator permissionEvaluator;
  private final NotificationEventPublisher notificationEvents;

  @org.springframework.beans.factory.annotation.Value("${app.google.client-id:}")
  private String googleClientId;

  @org.springframework.beans.factory.annotation.Value("${app.google.client-secret:}")
  private String googleClientSecret;

  @org.springframework.beans.factory.annotation.Value("${app.google.redirect-uri:}")
  private String googleRedirectUri;

  private Integer currentOrganizationId() {
    return current.organizationId();
  }


  private Homework requireHomework(Integer id) {
    return homeworks
        .findByIdAndOrganizationId(id, currentOrganizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Homework not found"));
  }

  public String role() {
    return current.role();
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Integer standard) {
    Integer y = current.academicYearId();
    if (y == null) return ApiResponseDto.success(List.of());
    Set<Integer> visible = familyStandards(y);
    Set<Integer> visibleSubjects = null;
    if (visible == null && !"ADMIN".equalsIgnoreCase(current.role())) {
      HomeworkViewScope scope = homeworkViewScope();
      visible = scope.standardIds();
      visibleSubjects = scope.subjectIds();
    }
    if (visible != null && visible.isEmpty()) return ApiResponseDto.success(List.of());
    List<Homework> rows = homeworks.findVisibleForYear(
        currentOrganizationId(), y, standard, visible != null,
        visible == null ? List.of(-1) : List.copyOf(visible));
    if (visibleSubjects != null) {
      Set<Integer> subjectIds = visibleSubjects;
      rows = rows.stream().filter(row -> subjectIds.contains(row.getSubjectId())).toList();
    }
    List<Map<String, Object>> data = homeworkResponses(rows);
    return ApiResponseDto.success(data);
  }

  @Transactional
  public ApiResponseDto<?> create(HomeworkRequestDto b) {
    Integer y = b.getAcademicYearId();
    Integer standard = b.getStandardId(), subject = b.getSubjectId();
    validateWriteScope("ADD", standard, subject, null);
    String title = b.getTitle();
    Homework h = new Homework();
    h.setOrganizationId(currentOrganizationId());
    h.setAcademicYearId(y);
    h.setStandardId(standard);
    h.setSubjectId(subject);
    h.setTeacherId(current.userId());
    h.setTitle(title);
    h.setDescription(java.util.Objects.toString(b.getDescription(), null));
    h.setDueDate(datetime(b.getDueDate()));
    h.setTotalMarks(b.getTotalMarks() == null ? 100 : b.getTotalMarks());
    h.setSubmissionType(b.getSubmissionType() == null
        ? HomeworkSubmissionType.HARD_SUBMISSION : b.getSubmissionType());
    h.setStatus(b.getStatus() == null ? HomeworkStatus.PUBLISHED : b.getStatus());
    Homework saved = homeworks.save(h);
    if (saved.getStatus() == HomeworkStatus.PUBLISHED)
      notificationEvents.publish(NotificationEvent.of(
          "homework", currentOrganizationId(), current.userId(), saved.getId(),
          saved.getTitle(), java.util.Objects.toString(saved.getDescription(), saved.getTitle()),
          "STANDARD_STUDENTS", List.of(), List.of(saved.getStandardId()), List.of(),
          saved.getAcademicYearId()).withSubject(saved.getSubjectId()));
    Map<String, Object> response = homeworkResponse(saved);
    return ApiResponseDto.success("Homework created successfully", response)
        .withExtra("homework", response);
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, HomeworkRequestDto b) {
    Homework h = requireHomework(id);
    validateWriteScope("EDIT", h.getStandardId(), h.getSubjectId(), h.getTeacherId());
    if (!submissions.findAllByHomeworkId(id).isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Homework details cannot be edited after a student submission exists.");
    }
    if (b.getTitle() != null) h.setTitle(java.util.Objects.toString(b.getTitle(), null));
    if (b.getDescription() != null) h.setDescription(java.util.Objects.toString(b.getDescription(), null));
    if (b.getDueDate() != null) h.setDueDate(datetime(b.getDueDate()));
    if (b.getTotalMarks() != null) h.setTotalMarks(b.getTotalMarks());
    if (b.getSubmissionType() != null) h.setSubmissionType(b.getSubmissionType());
    boolean publishing = h.getStatus() == HomeworkStatus.DRAFT && b.getStatus() == HomeworkStatus.PUBLISHED;
    if (b.getStatus() != null) h.setStatus(b.getStatus());
    if (publishing)
      notificationEvents.publish(NotificationEvent.of(
          "homework", currentOrganizationId(), current.userId(), h.getId(),
          h.getTitle(), java.util.Objects.toString(h.getDescription(), h.getTitle()),
          "STANDARD_STUDENTS", List.of(), List.of(h.getStandardId()), List.of(),
          h.getAcademicYearId()).withSubject(h.getSubjectId()));
    return ApiResponseDto.success("Homework updated successfully", homeworkResponse(homeworks.save(h)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Homework h = requireHomework(id);
    validateWriteScope("DELETE", h.getStandardId(), h.getSubjectId(), h.getTeacherId());
    submissions.deleteAll(submissions.findAllByHomeworkId(id));
    homeworks.delete(h);
    return ApiResponseDto.success("Homework deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<?> dueDate(Integer id, HomeworkDueDateRequestDto b) {
    Homework h = requireHomework(id);
    validateWriteScope("EDIT", h.getStandardId(), h.getSubjectId(), h.getTeacherId());
    h.setDueDate(datetime(b.getDueDate()));
    return ApiResponseDto.success("Due date updated successfully", homeworkResponse(homeworks.save(h)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> submissions(Integer id) {
    Homework h = requireHomework(id);
    Map<Integer, HomeworkSubmission> submittedByStudent = new HashMap<>();
    submissions.findAllByHomeworkId(id).forEach(row -> submittedByStudent.put(row.getStudentId(), row));
    List<StudentStandard> roster = enrollments
        .findAllByStandard_IdAndOrganization_IdAndAcademicYear_IdOrderByStudent_RollNumberAsc(
            h.getStandardId(), currentOrganizationId(), h.getAcademicYearId());
    List<Map<String, Object>> rows = new ArrayList<>(roster.size());
    for (StudentStandard enrollment : roster) {
      Student student = enrollment.getStudent();
      if (student == null || student.getId() == null) continue;
      HomeworkSubmission submission = submittedByStudent.get(student.getId());
      Map<String, Object> row = new LinkedHashMap<>();
      if (submission != null) {
        row.put("id", submission.getId());
        row.put("submission_date", submission.getSubmissionDate());
        row.put("file_details", submission.getFileDetails());
        row.put("marks_obtained", submission.getMarksObtained());
        row.put("feedback", submission.getFeedback());
      }
      row.put("homework_id", id);
      row.put("student_id", student.getId());
      row.put("submitted", submission != null);
      row.put("status", submission == null ? "NOT_SUBMITTED" : submission.getStatus());
      Map<String, Object> studentData = new LinkedHashMap<>();
      studentData.put("id", student.getId());
      studentData.put("first_name", student.getFirstName());
      studentData.put("last_name", student.getLastName());
      studentData.put("roll_number", student.getRollNumber());
      row.put("Student", studentData);
      row.put("student_name", (Objects.toString(student.getFirstName(), "") + " "
          + Objects.toString(student.getLastName(), "")).trim());
      rows.add(row);
    }
    long expected = rows.size();
    long submittedCount = rows.stream().filter(row -> Boolean.TRUE.equals(row.get("submitted"))).count();
    Map<String, Object> stats =
        Map.of(
            "total_students",
            expected,
            "submitted",
            submittedCount,
            "pending",
            Math.max(0, expected - submittedCount),
            "graded",
            rows.stream().filter(x -> x.get("marks_obtained") != null).count());
    return ApiResponseDto.success(rows).withExtra("statistics", stats);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> mySubmission(Integer homeworkId) {
    Homework h = requireHomework(homeworkId);
    Integer sid = currentStudentId();
    if (!enrolled(h, sid))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Homework not found");
    var s =
        submissions
            .findByHomeworkIdAndStudentId(homeworkId, sid)
            .map(this::submissionMap)
            .orElse(null);
    return ApiResponseDto.success(s).withExtra("submission", s);
  }

  @Transactional
  public ApiResponseDto<?> grade(HomeworkGradeRequestDto b) {
    Integer submissionId = b.getSubmissionId();
    HomeworkSubmission s =
        submissions
            .findById(submissionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));
    Homework h = requireHomework(s.getHomeworkId());
    if (!Objects.equals(h.getOrganizationId(), currentOrganizationId()))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found");
    validateWriteScope("EDIT", h.getStandardId(), h.getSubjectId(), h.getTeacherId());
    s.setMarksObtained(b.getMarksObtained());
    s.setFeedback(java.util.Objects.toString(b.getFeedback(), null));
    s.setStatus(b.getStatus() == null ? HomeworkSubmissionStatus.APPROVED : b.getStatus());
    return ApiResponseDto.success(
        "Submission graded successfully", submissionMap(submissions.save(s)));
  }

  @Transactional
  public ApiResponseDto<?> handIn(Integer id) {
    Homework h = requireHomework(id);
    Integer sid = currentStudentId();
    if (!enrolled(h, sid))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Homework not found");
    var s =
        submissions
            .findByHomeworkIdAndStudentId(id, sid)
            .orElseGet(
                () -> {
                  HomeworkSubmission n = new HomeworkSubmission();
                  n.setHomeworkId(id);
                  n.setStudentId(sid);
                  return n;
                });
    s.setStatus(HomeworkSubmissionStatus.SUBMITTED);
    return ApiResponseDto.success(
        "Homework marked as handed in", submissionMap(submissions.save(s)));
  }

  @Transactional
  public ApiResponseDto<?> upload(Integer id, List<MultipartFile> files) {
    Homework h = requireHomework(id);
    Integer sid = currentStudentId();
    if (!enrolled(h, sid))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Homework not found");
    var s =
        submissions
            .findByHomeworkIdAndStudentId(id, sid)
            .orElseGet(
                () -> {
                  HomeworkSubmission n = new HomeworkSubmission();
                  n.setHomeworkId(id);
                  n.setStudentId(sid);
                  return n;
                });
    Path root =
        Path.of(
                "uploads",
                "homework",
                String.valueOf(currentOrganizationId()),
                String.valueOf(id),
                String.valueOf(sid))
            .toAbsolutePath()
            .normalize();
    List<Map<String, Object>> saved =
        new ArrayList<>(s.getFileDetails() == null ? List.of() : s.getFileDetails());
    try {
      Files.createDirectories(root);
      for (MultipartFile file : files) saved.add(storeSubmissionFile(root, file));
    } catch (java.io.IOException e) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Could not store submission files");
    }
    s.setFileDetails(saved);
    s.setStatus(HomeworkSubmissionStatus.SUBMITTED);
    return ApiResponseDto.success(
        "Homework submitted successfully", submissionMap(submissions.save(s)));
  }

  /** Stores one submission file beneath the student's scoped homework directory. */
  private Map<String, Object> storeSubmissionFile(Path root, MultipartFile file)
      throws java.io.IOException {
    if (file.getSize() > 10L * 1024 * 1024) {
      throw badRequestException("Each file must be no larger than 10 MB");
    }
    String token = UUID.randomUUID().toString();
    String name = Path.of(Objects.requireNonNullElse(file.getOriginalFilename(), "upload.bin"))
        .getFileName()
        .toString();
    Path destination = root.resolve(token + "-" + name).normalize();
    if (!destination.startsWith(root)) throw badRequestException("Invalid filename");
    file.transferTo(destination);
    return Map.of(
        "fileId", token,
        "fileName", name,
        "path", destination.toString(),
        "webViewLink", "/api/homework/files/" + token);
  }

  @Transactional(readOnly = true)
  public ResponseEntityResource file(String id) {
    List<Integer> scopedIds =
        homeworks.findAllByOrganizationId(currentOrganizationId()).stream().map(Homework::getId).toList();
    for (HomeworkSubmission s : submissions.findAllByHomeworkIdIn(scopedIds)) {
      if (s.getFileDetails() == null) continue;
      for (Map<String, Object> f : s.getFileDetails())
        if (id.equals(String.valueOf(f.get("fileId")))) {
          Path p = Path.of(String.valueOf(f.get("path"))).toAbsolutePath().normalize();
          if (!Files.isRegularFile(p))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
          return new ResponseEntityResource(p, String.valueOf(f.get("fileName")));
        }
    }
    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
  }

  @Transactional
  public ApiResponseDto<?> reminder(Integer id) {
    Homework h = requireHomework(id);
    validateWriteScope("EDIT", h.getStandardId(), h.getSubjectId(), h.getTeacherId());
    var enrolled =
        enrollments.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            h.getStandardId(), currentOrganizationId(), h.getAcademicYearId());
    Set<Integer> recipientIds = new HashSet<>();
    Set<String> recipientEmails = new HashSet<>();
    for (StudentStandard enrollment : enrolled) {
      Student s = enrollment.getStudent();
      for (String email :
          List.of(
              Objects.toString(s.getEmail(), ""),
              Objects.toString(s.getParentEmail(), ""),
              Objects.toString(s.getFatherEmail(), ""),
              Objects.toString(s.getMotherEmail(), "")))
        if (!email.isBlank()) recipientEmails.add(email.trim());
    }
    users.findAllByOrganization_IdAndEmailIgnoreCaseIn(currentOrganizationId(), recipientEmails).stream()
        .map(User::getId).forEach(recipientIds::add);
    Organization organization = entityManager.getReference(Organization.class, currentOrganizationId());
    List<Notification> pendingNotifications = new ArrayList<>();
    for (Integer userId : recipientIds) {
      Notification n = new Notification();
      n.setOrganization(organization);
      n.setTitle("Homework reminder: " + h.getTitle());
      n.setBody("Reminder: homework is due " + h.getDueDate().toLocalDate() + ".");
      n.setType("homework");
      n.setAction("reminder");
      n.setReferenceId(id);
      n.setTargetType("user");
      n.setTargetId(userId);
      n.setExtraData(
          Map.of("homework_id", id, "title", h.getTitle(), "due_date", h.getDueDate().toString()));
      n.setSentBy(current.userId());
      pendingNotifications.add(n);
    }
    notifications.saveAll(pendingNotifications);
    notificationEvents.publish(NotificationEvent.of(
        "homework", currentOrganizationId(), current.userId(), h.getId(),
        "Homework reminder: " + h.getTitle(),
        "Reminder: homework is due " + h.getDueDate().toLocalDate() + ".",
        "STANDARD_STUDENTS", List.of(), List.of(h.getStandardId()), List.of(),
        h.getAcademicYearId()).withSubject(h.getSubjectId()));
    return ApiResponseDto.success(
        "Homework reminders queued",
        Map.of("homework_id", id, "recipients", recipientIds.size(), "sent", recipientIds.size()));
  }

  @Transactional
  public ApiResponseDto<?> configureDrive(DriveConfigurationRequestDto b) {
    if (googleClientId.isBlank() || googleClientSecret.isBlank())
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "Google Drive OAuth credentials are not configured on the server");
    String redirectUri = b.getRedirectUri() == null || b.getRedirectUri().isBlank()
        ? googleRedirectUri
        : b.getRedirectUri();
    if (redirectUri == null || redirectUri.isBlank())
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "Google Drive redirect URI is not configured on the server");
    Map<?, ?> tokens = exchangeDriveAuthorization(b.getAuthCode(), redirectUri);
    String refresh = tokens == null ? null : String.valueOf(tokens.get("refresh_token"));
    String access = tokens == null ? null : String.valueOf(tokens.get("access_token"));
    if (refresh == null || refresh.isBlank() || "null".equals(refresh))
      throw badRequestException("Google did not return a refresh token; authorize again and grant offline access");
    saveDriveConfiguration(access, refresh);
    return ApiResponseDto.success(
        "Google Drive configured successfully", Map.of("configured", true));
  }

  /** Exchanges the short-lived Google OAuth code while preserving the existing client error response. */
  private Map<?, ?> exchangeDriveAuthorization(String code, String redirect) {
    org.springframework.util.MultiValueMap<String, String> form =
        new org.springframework.util.LinkedMultiValueMap<>();
    form.add("code", code);
    form.add("client_id", googleClientId);
    form.add("client_secret", googleClientSecret);
    form.add("redirect_uri", redirect);
    form.add("grant_type", "authorization_code");
    try {
      return org.springframework.web.client.RestClient.create()
              .post()
              .uri("https://oauth2.googleapis.com/token")
              .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(Map.class);
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Google Drive authorization code could not be exchanged");
    }
  }

  /** Upserts the encrypted organization configuration values returned by Google. */
  private void saveDriveConfiguration(String access, String refresh) {
    Map<String, Object> data = new LinkedHashMap<>();
    var c =
        configs
            .findByOrganization_IdAndConfigType(currentOrganizationId(), "GOOGLE_DRIVE")
            .orElseGet(
                () -> {
                  OrganizationConfiguration x = new OrganizationConfiguration();
                  x.setOrganization(entityManager.getReference(Organization.class, currentOrganizationId()));
                  x.setConfigType("GOOGLE_DRIVE");
                  x.setActive(true);
                  x.setCreatedBy(current.userId());
                  x.setCreatedAt(Instant.now());
                  return x;
                });
    if (c.getConfigData() != null) data.putAll(c.getConfigData());
    data.put("access_token", access);
    data.put("refresh_token", refresh);
    c.setConfigData(data);
    c.setActive(true);
    c.setUpdatedBy(current.userId());
    c.setUpdatedAt(Instant.now());
    configs.save(c);
  }

  private Integer currentStudentId() {
    User u = current.requireUser(current.userId());
    return students
        .findFirstByOrganization_IdAndEmailIgnoreCase(currentOrganizationId(), u.getEmail())
        .map(Student::getId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account not linked"));
  }

  private boolean enrolled(Homework h, Integer student) {
    return enrollments
        .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(student, currentOrganizationId(), h.getAcademicYearId())
        .map(x -> x.getStandard().getId().equals(h.getStandardId()))
        .orElse(false);
  }

  private Set<Integer> familyStandards(Integer year) {
    String role = current.role();
    if (!List.of("STUDENT", "PARENT").contains(role)) return null;
    User u = current.requireUser(current.userId());
    List<Integer> childIds =
        students.findAllByOrganization_Id(currentOrganizationId()).stream()
            .filter(
                student ->
                    "STUDENT".equals(role)
                        ? same(student.getEmail(), u.getEmail())
                        : same(student.getParentEmail(), u.getEmail())
                            || same(student.getFatherEmail(), u.getEmail())
                            || same(student.getMotherEmail(), u.getEmail())
                            || phone(student.getParentPhone(), u.getPhone())
                            || phone(student.getFatherPhone(), u.getPhone())
                            || phone(student.getMotherPhone(), u.getPhone()))
            .map(Student::getId)
            .toList();
    if (childIds.isEmpty()) return Set.of();
    return enrollments
        .findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
            childIds, currentOrganizationId(), year)
        .stream()
        .map(enrollment -> enrollment.getStandard().getId())
        .collect(java.util.stream.Collectors.toSet());
  }

  private HomeworkViewScope homeworkViewScope() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    String scope = permissionEvaluator.classSubjectScope(authentication, "VIEW", "HOMEWORK");
    Set<Integer> standardIds = null;
    Set<Integer> subjectIds = null;
    if ("CLASS".equals(scope) || "SUBJECT".equals(scope)) {
      boolean subjectScope = "SUBJECT".equals(scope);
      List<TeacherStandardSubject> assignments = currentAssignments();
      standardIds = assignments.stream()
          .filter(a -> !subjectScope || "SUBJECT_TEACHER".equalsIgnoreCase(a.getType()))
          .map(a -> a.getStandard() == null ? null : a.getStandard().getId())
          .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
      if (subjectScope) {
        subjectIds = assignments.stream()
            .filter(a -> "SUBJECT_TEACHER".equalsIgnoreCase(a.getType()))
            .map(a -> a.getSubject() == null ? null : a.getSubject().getId())
            .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
      }
    } else if (!"ALL".equals(scope)) {
      standardIds = Set.of(-1);
    }

    String standardScope = permissionEvaluator.standardViewScope(authentication);
    if (!"ALL".equals(standardScope)) {
      Set<Integer> cap = currentAssignments().stream()
          .filter(a -> !"SUBJECT".equals(standardScope)
              || "SUBJECT_TEACHER".equalsIgnoreCase(a.getType()))
          .map(a -> a.getStandard() == null ? null : a.getStandard().getId())
          .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
      if (standardScope == null) cap = Set.of(-1);
      if (standardIds == null) standardIds = cap;
      else {
        Set<Integer> finalCap = cap;
        standardIds = standardIds.stream().filter(finalCap::contains)
            .collect(java.util.stream.Collectors.toSet());
      }
    }
    return new HomeworkViewScope(standardIds, subjectIds);
  }

  private void validateWriteScope(
      String action, Integer standardId, Integer subjectId, Integer createdById) {
    if ("ADMIN".equalsIgnoreCase(current.role())) return;
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    String scope = permissionEvaluator.classSubjectScope(authentication, action, "HOMEWORK");
    if (scope == null) throw new AccessDeniedException("Homework write scope is not granted");
    if ("OWN".equals(scope)) {
      if (createdById != null && createdById.equals(current.userId())) return;
      throw new AccessDeniedException("Homework is outside the caller's own scope");
    }
    if (standardId == null) throw new AccessDeniedException("A class is required for scoped homework writes");
    boolean subjectScope = "SUBJECT".equals(scope);
    if (!"ALL".equals(scope) && !hasTeacherAssignment(standardId, subjectId, subjectScope))
      throw new AccessDeniedException("Class or subject is outside the caller's homework scope");

    String standardScope = permissionEvaluator.standardViewScope(authentication);
    if (!"ALL".equals(standardScope)
        && (standardScope == null
            || !hasTeacherAssignment(standardId, null, "SUBJECT".equals(standardScope))))
      throw new AccessDeniedException("Class is outside the caller's standard access scope");
  }

  private boolean hasTeacherAssignment(Integer standardId, Integer subjectId, boolean subjectScope) {
    return currentAssignments().stream()
        .filter(a -> a.getStandard() != null && standardId.equals(a.getStandard().getId()))
        .anyMatch(a -> !subjectScope
            || "SUBJECT_TEACHER".equalsIgnoreCase(a.getType())
                && (subjectId == null || a.getSubject() != null
                    && subjectId.equals(a.getSubject().getId())));
  }

  private List<TeacherStandardSubject> currentAssignments() {
    Integer yearId = current.academicYearId();
    return teacherAssignments.findForUser(current.userId(), currentOrganizationId()).stream()
        .filter(a -> yearId == null || a.getAcademicYear() != null
            && yearId.equals(a.getAcademicYear().getId())).toList();
  }

  private record HomeworkViewScope(Set<Integer> standardIds, Set<Integer> subjectIds) {}

  private Map<String, Object> homeworkResponse(Homework homework) {
    return homeworkResponses(List.of(homework)).get(0);
  }

  /** Loads all related counts and names once for the supplied homework rows. */
  private List<Map<String, Object>> homeworkResponses(List<Homework> rows) {
    if (rows.isEmpty()) return List.of();
    Integer organizationId = currentOrganizationId();
    List<Integer> homeworkIds = rows.stream().map(Homework::getId).distinct().toList();
    List<Integer> standardIds = rows.stream().map(Homework::getStandardId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> subjectIds = rows.stream().map(Homework::getSubjectId)
        .filter(Objects::nonNull).distinct().toList();
    List<Integer> yearIds = rows.stream().map(Homework::getAcademicYearId)
        .filter(Objects::nonNull).distinct().toList();
    Map<Integer, Long> submittedCounts = submissions.countByHomeworkIds(homeworkIds).stream()
        .collect(java.util.stream.Collectors.toMap(row -> ((Number) row[0]).intValue(),
            row -> ((Number) row[1]).longValue()));
    Map<HomeworkScope, Integer> classSizes = standardIds.isEmpty() || yearIds.isEmpty()
        ? Map.of()
        : enrollments.countByOrganizationYearsAndStandards(
                organizationId, yearIds, standardIds).stream()
            .collect(java.util.stream.Collectors.toMap(
                row -> new HomeworkScope(((Number) row[0]).intValue(), ((Number) row[1]).intValue()),
                row -> ((Number) row[2]).intValue()));
    Map<Integer, String> standardNames = standardIds.isEmpty() ? Map.of()
        : standards.findAllByOrganization_IdAndIdIn(organizationId, standardIds).stream()
            .collect(java.util.stream.Collectors.toMap(Standard::getId, Standard::getDisplayLabel));
    Map<Integer, String> subjectNames = subjectIds.isEmpty() ? Map.of()
        : subjects.findAllByOrganization_IdAndIdIn(organizationId, subjectIds).stream()
            .collect(java.util.stream.Collectors.toMap(Subject::getId, Subject::getName));
    return rows.stream().map(homework -> homeworkResponse(
        homework, submittedCounts, classSizes, standardNames, subjectNames)).toList();
  }

  private record HomeworkScope(Integer yearId, Integer standardId) {}

  private Map<String, Object> homeworkResponse(
      Homework h,
      Map<Integer, Long> submittedCounts,
      Map<HomeworkScope, Integer> classSizes,
      Map<Integer, String> standardNames,
      Map<Integer, String> subjectNames) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", h.getId());
    m.put("organization_id", h.getOrganizationId());
    m.put("academic_year_id", h.getAcademicYearId());
    m.put("standard_id", h.getStandardId());
    m.put("subject_id", h.getSubjectId());
    m.put("teacher_id", h.getTeacherId());
    m.put("title", h.getTitle());
    m.put("description", h.getDescription());
    m.put("due_date", h.getDueDate());
    m.put("total_marks", h.getTotalMarks());
    m.put("submission_type", h.getSubmissionType());
    m.put("status", h.getStatus());
    m.put("submitted_count", submittedCounts.getOrDefault(h.getId(), 0L));
    m.put("class_size", classSizes.getOrDefault(
        new HomeworkScope(h.getAcademicYearId(), h.getStandardId()), 0));
    m.put("standard_name", standardNames.get(h.getStandardId()));
    m.put("subject_name", subjectNames.get(h.getSubjectId()));
    return m;
  }

  private Map<String, Object> submissionMap(HomeworkSubmission s) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", s.getId());
    m.put("homework_id", s.getHomeworkId());
    m.put("student_id", s.getStudentId());
    m.put("submission_date", s.getSubmissionDate());
    m.put("file_details", s.getFileDetails());
    m.put("marks_obtained", s.getMarksObtained());
    m.put("status", s.getStatus());
    m.put("feedback", s.getFeedback());
    students.findByIdAndOrganization_Id(s.getStudentId(), currentOrganizationId())
        .ifPresent(student -> {
          Map<String, Object> studentData = new LinkedHashMap<>();
          studentData.put("id", student.getId());
          studentData.put("first_name", student.getFirstName());
          studentData.put("last_name", student.getLastName());
          studentData.put("roll_number", student.getRollNumber());
          m.put("Student", studentData);
          m.put("student_name", (student.getFirstName() + " " + student.getLastName()).trim());
        });
    return m;
  }




  private LocalDateTime datetime(Object x) {
    try {
      return LocalDateTime.parse(String.valueOf(x).replace("Z", ""));
    } catch (Exception e) {
      try {
        return LocalDate.parse(String.valueOf(x).substring(0, 10)).atTime(23, 59);
      } catch (Exception z) {
        throw badRequestException("Invalid due_date");
      }
    }
  }

  private boolean same(String a, String b) {
    return a != null && b != null && a.equalsIgnoreCase(b);
  }

  private boolean phone(String a, String b) {
    if (a == null || b == null) return false;
    String x = a.replaceAll("\\D", ""), y = b.replaceAll("\\D", "");
    return x.length() > 9
        && y.length() > 9
        && x.substring(x.length() - 10).equals(y.substring(y.length() - 10));
  }

  public record ResponseEntityResource(Path path, String fileName) {}
}
