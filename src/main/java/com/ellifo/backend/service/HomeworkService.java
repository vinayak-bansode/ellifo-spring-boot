package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class HomeworkService {
  private final HomeworkRepository homeworks;
  private final HomeworkSubmissionRepository submissions;
  private final NotificationRepository notifications;
  private final CurrentUserService current;
  private final OrganizationService organizations;
  private final AcademicYearRepository years;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final UserRepository users;
  private final StandardRepository standards;
  private final SubjectRepository subjects;
  private final OrganizationRepository orgs;
  private final OrganizationConfigurationRepository configs;

  @org.springframework.beans.factory.annotation.Value("${GOOGLE_CLIENT_ID:}")
  private String googleClientId;

  @org.springframework.beans.factory.annotation.Value("${GOOGLE_CLIENT_SECRET:}")
  private String googleClientSecret;

  private Integer org() {
    return current.organizationId();
  }

  private ResponseStatusException bad(String x) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, x);
  }

  private Homework require(Integer id) {
    return homeworks
        .findByIdAndOrganizationId(id, org())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Homework not found"));
  }

  private Integer year() {
    return organizations.currentAcademicYearId(org());
  }

  public String role() {
    return current.role();
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(Integer standard) {
    Integer y = year();
    if (y == null) return ApiResponseDto.success(List.of());
    Set<Integer> visible = familyStandards(y);
    var data =
        homeworks.findAllByOrganizationIdAndAcademicYearId(org(), y).stream()
            .filter(h -> standard == null || h.getStandardId().equals(standard))
            .filter(h -> visible == null || visible.contains(h.getStandardId()))
            .filter(h -> visible == null || !"DRAFT".equals(h.getStatus()))
            .map(this::map)
            .toList();
    return ApiResponseDto.success(data);
  }

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> b) {
    Integer y = integer(b.get("academic_year_id"));
    if (y == null) y = year();
    Integer standard = integer(b.get("standard_id")), subject = integer(b.get("subject_id"));
    String title = str(b.get("title"));
    if (y == null || standard == null || subject == null || title == null)
      throw bad("Academic year, standard, subject, and title are required");
    if (years.findByIdAndOrganization_Id(y, org()).isEmpty()
        || standards.findByIdAndOrganization_Id(standard, org()).isEmpty()
        || subjects.findByIdAndOrganization_Id(subject, org()).isEmpty())
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "Academic year, standard, or subject not found in this organization");
    Homework h = new Homework();
    h.setOrganizationId(org());
    h.setAcademicYearId(y);
    h.setStandardId(standard);
    h.setSubjectId(subject);
    h.setTeacherId(current.userId());
    h.setTitle(title);
    h.setDescription(str(b.get("description")));
    h.setDueDate(datetime(b.get("due_date")));
    h.setTotalMarks(integer(b.get("total_marks")) == null ? 100 : integer(b.get("total_marks")));
    h.setSubmissionType(
        Objects.requireNonNullElse(str(b.get("submission_type")), "HARD_SUBMISSION"));
    h.setStatus(Objects.requireNonNullElse(str(b.get("status")), "PUBLISHED"));
    return ApiResponseDto.success("Homework created successfully", map(homeworks.save(h)));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> b) {
    Homework h = require(id);
    if (b.containsKey("title")) h.setTitle(str(b.get("title")));
    if (b.containsKey("description")) h.setDescription(str(b.get("description")));
    if (b.containsKey("due_date")) h.setDueDate(datetime(b.get("due_date")));
    if (b.containsKey("total_marks")) h.setTotalMarks(integer(b.get("total_marks")));
    if (b.containsKey("submission_type")) h.setSubmissionType(str(b.get("submission_type")));
    if (b.containsKey("status")) h.setStatus(str(b.get("status")));
    return ApiResponseDto.success("Homework updated successfully", map(homeworks.save(h)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    Homework h = require(id);
    submissions.deleteAll(submissions.findAllByHomeworkId(id));
    homeworks.delete(h);
    return ApiResponseDto.success("Homework deleted successfully", Map.of("id", id));
  }

  @Transactional
  public ApiResponseDto<?> dueDate(Integer id, Map<String, Object> b) {
    Homework h = require(id);
    h.setDueDate(datetime(b.get("due_date")));
    return ApiResponseDto.success("Due date updated successfully", map(homeworks.save(h)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> submissions(Integer id) {
    Homework h = require(id);
    List<Map<String, Object>> rows =
        submissions.findAllByHomeworkId(id).stream().map(this::submissionMap).toList();
    long expected =
        enrollments
            .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                h.getStandardId(), org(), h.getAcademicYearId())
            .size();
    Map<String, Object> stats =
        Map.of(
            "total_students",
            expected,
            "submitted",
            rows.size(),
            "pending",
            Math.max(0, expected - rows.size()),
            "graded",
            rows.stream().filter(x -> x.get("marks_obtained") != null).count());
    return ApiResponseDto.success(rows).withExtra("statistics", stats);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> mySubmission(Integer homeworkId) {
    Homework h = require(homeworkId);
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
  public ApiResponseDto<?> grade(Map<String, Object> b) {
    Integer submissionId = integer(b.get("submission_id"));
    HomeworkSubmission s =
        submissions
            .findById(submissionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));
    Homework h = require(s.getHomeworkId());
    if (!Objects.equals(h.getOrganizationId(), org()))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found");
    s.setMarksObtained(new java.math.BigDecimal(String.valueOf(b.get("marks_obtained"))));
    s.setFeedback(str(b.get("feedback")));
    s.setStatus(Objects.requireNonNullElse(str(b.get("status")), "APPROVED"));
    return ApiResponseDto.success(
        "Submission graded successfully", submissionMap(submissions.save(s)));
  }

  @Transactional
  public ApiResponseDto<?> handIn(Integer id) {
    Homework h = require(id);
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
    s.setStatus("SUBMITTED");
    return ApiResponseDto.success(
        "Homework marked as handed in", submissionMap(submissions.save(s)));
  }

  @Transactional
  public ApiResponseDto<?> upload(Integer id, List<MultipartFile> files) {
    Homework h = require(id);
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
                String.valueOf(org()),
                String.valueOf(id),
                String.valueOf(sid))
            .toAbsolutePath()
            .normalize();
    List<Map<String, Object>> saved =
        new ArrayList<>(s.getFileDetails() == null ? List.of() : s.getFileDetails());
    try {
      Files.createDirectories(root);
      for (MultipartFile file : files) {
        if (file.getSize() > 10L * 1024 * 1024) throw bad("Each file must be no larger than 10 MB");
        String token = UUID.randomUUID().toString(),
            name =
                Path.of(Objects.requireNonNullElse(file.getOriginalFilename(), "upload.bin"))
                    .getFileName()
                    .toString();
        Path dest = root.resolve(token + "-" + name).normalize();
        if (!dest.startsWith(root)) throw bad("Invalid filename");
        file.transferTo(dest);
        saved.add(
            Map.of(
                "fileId",
                token,
                "fileName",
                name,
                "path",
                dest.toString(),
                "webViewLink",
                "/api/homework/files/" + token));
      }
    } catch (java.io.IOException e) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Could not store submission files");
    }
    s.setFileDetails(saved);
    s.setStatus("SUBMITTED");
    return ApiResponseDto.success(
        "Homework submitted successfully", submissionMap(submissions.save(s)));
  }

  @Transactional(readOnly = true)
  public ResponseEntityResource file(String id) {
    List<Integer> scopedIds =
        homeworks.findAllByOrganizationId(org()).stream().map(Homework::getId).toList();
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
    Homework h = require(id);
    var enrolled =
        enrollments.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            h.getStandardId(), org(), h.getAcademicYearId());
    Set<Integer> recipientIds = new HashSet<>();
    for (StudentStandard enrollment : enrolled) {
      Student s = enrollment.getStudent();
      for (String email :
          List.of(
              Objects.toString(s.getEmail(), ""),
              Objects.toString(s.getParentEmail(), ""),
              Objects.toString(s.getFatherEmail(), ""),
              Objects.toString(s.getMotherEmail(), "")))
        if (!email.isBlank())
          users
              .findAllByOrganization_IdAndEmailIgnoreCase(org(), email)
              .forEach(u -> recipientIds.add(u.getId()));
    }
    for (Integer userId : recipientIds) {
      Notification n = new Notification();
      n.setOrganization(orgs.findById(org()).orElseThrow());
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
      notifications.save(n);
    }
    return ApiResponseDto.success(
        "Homework reminders queued",
        Map.of("homework_id", id, "recipients", recipientIds.size(), "sent", recipientIds.size()));
  }

  @Transactional
  public ApiResponseDto<?> configureDrive(Map<String, Object> b) {
    String code = str(b.get("authCode")), redirect = str(b.get("redirectUri"));
    if (code == null) throw bad("Missing authorization code");
    if (googleClientId.isBlank() || googleClientSecret.isBlank())
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "Google Drive OAuth credentials are not configured on the server");
    if (redirect == null) throw bad("Google OAuth redirect URI is required");
    org.springframework.util.MultiValueMap<String, String> form =
        new org.springframework.util.LinkedMultiValueMap<>();
    form.add("code", code);
    form.add("client_id", googleClientId);
    form.add("client_secret", googleClientSecret);
    form.add("redirect_uri", redirect);
    form.add("grant_type", "authorization_code");
    Map<?, ?> tokens;
    try {
      tokens =
          org.springframework.web.client.RestClient.create()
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
    String refresh = tokens == null ? null : String.valueOf(tokens.get("refresh_token")),
        access = tokens == null ? null : String.valueOf(tokens.get("access_token"));
    if (refresh == null || refresh.isBlank() || "null".equals(refresh))
      throw bad("Google did not return a refresh token; authorize again and grant offline access");
    Map<String, Object> data = new LinkedHashMap<>();
    var c =
        configs
            .findByOrganization_IdAndConfigType(org(), "GOOGLE_DRIVE")
            .orElseGet(
                () -> {
                  OrganizationConfiguration x = new OrganizationConfiguration();
                  x.setOrganization(orgs.findById(org()).orElseThrow());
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
    return ApiResponseDto.success(
        "Google Drive configured successfully", Map.of("configured", true));
  }

  private Integer currentStudentId() {
    User u = current.requireUser(current.userId());
    return students
        .findFirstByOrganization_IdAndEmailIgnoreCase(org(), u.getEmail())
        .map(Student::getId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account not linked"));
  }

  private boolean enrolled(Homework h, Integer student) {
    return enrollments
        .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(student, org(), h.getAcademicYearId())
        .map(x -> x.getStandard().getId().equals(h.getStandardId()))
        .orElse(false);
  }

  private Set<Integer> familyStandards(Integer year) {
    String role = current.role();
    if (!List.of("STUDENT", "PARENT").contains(role)) return null;
    User u = current.requireUser(current.userId());
    Set<Integer> ids = new HashSet<>();
    for (Student s : students.findAllByOrganization_Id(org()))
      if ("STUDENT".equals(role)
          ? same(s.getEmail(), u.getEmail())
          : same(s.getParentEmail(), u.getEmail())
              || same(s.getFatherEmail(), u.getEmail())
              || same(s.getMotherEmail(), u.getEmail())
              || phone(s.getParentPhone(), u.getPhone())
              || phone(s.getFatherPhone(), u.getPhone())
              || phone(s.getMotherPhone(), u.getPhone()))
        enrollments
            .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(s.getId(), org(), year)
            .ifPresent(x -> ids.add(x.getStandard().getId()));
    return ids;
  }

  private Map<String, Object> map(Homework h) {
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
    m.put("submitted_count", submissions.countByHomeworkId(h.getId()));
    m.put(
        "class_size",
        enrollments
            .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                h.getStandardId(), org(), h.getAcademicYearId())
            .size());
    m.put(
        "standard_name",
        standards
            .findByIdAndOrganization_Id(h.getStandardId(), org())
            .map(Standard::getClassName)
            .orElse(null));
    m.put(
        "subject_name",
        subjects
            .findByIdAndOrganization_Id(h.getSubjectId(), org())
            .map(Subject::getName)
            .orElse(null));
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
    return m;
  }

  private String str(Object x) {
    return x == null || String.valueOf(x).isBlank() ? null : String.valueOf(x).trim();
  }

  private Integer integer(Object x) {
    try {
      return x == null ? null : Integer.valueOf(String.valueOf(x));
    } catch (Exception e) {
      return null;
    }
  }

  private LocalDateTime datetime(Object x) {
    try {
      return LocalDateTime.parse(String.valueOf(x).replace("Z", ""));
    } catch (Exception e) {
      try {
        return LocalDate.parse(String.valueOf(x).substring(0, 10)).atTime(23, 59);
      } catch (Exception z) {
        throw bad("Invalid due_date");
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
