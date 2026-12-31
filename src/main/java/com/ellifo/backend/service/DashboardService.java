package com.ellifo.backend.service;

import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.dto.DashboardResponseDto;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.repository.FeePaymentRepository;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.AcademicPlannerRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.EnquiryRepository;
import com.ellifo.backend.repository.AdmissionRepository;
import com.ellifo.backend.repository.ExamRepository;
import com.ellifo.backend.repository.HomeworkRepository;
import com.ellifo.backend.repository.HomeworkSubmissionRepository;
import com.ellifo.backend.repository.StudentFeeRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;

@Service
@RequiredArgsConstructor
public class DashboardService {
  private final StudentRepository studentRepository;
  private final UserRepository userRepository;
  private final SubjectRepository subjectRepository;
  private final TeacherStandardSubjectRepository assignmentRepository;
  private final StudentFeeRepository studentFeeRepository;
  private final FeePaymentRepository feePaymentRepository;
  private final AttendanceRepository attendanceRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final FamilyService familyService;
  private final TimetableService timetableService;
  private final AcademicPlannerRepository plannerRepository;
  private final StandardRepository standardRepository;
  private final CurrentUserService currentUserService;
  private final EnquiryRepository enquiryRepository;
  private final AdmissionRepository admissionRepository;
  private final ExamRepository examRepository;
  private final HomeworkRepository homeworkRepository;
  private final HomeworkSubmissionRepository homeworkSubmissionRepository;
  private final PermissionEvaluator permissionEvaluator;

  @Transactional(readOnly = true)
  public DashboardResponseDto getDashboard(Integer userId, String date, Authentication authentication) {
    Integer organizationId = currentOrganizationId();
    User user =
        userRepository
            .findByIdAndOrganization_Id(userId, organizationId)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user was not found"));

    LocalDate dashboardDate = date == null || date.isBlank() ? LocalDate.now() : LocalDate.parse(date);
    String targetDate = dashboardDate.toString();
    String role = user.getRole();
    long studentCount = studentRepository.countByOrganization_IdAndStatus(organizationId, "ACTIVE");
    long teacherCount =
        userRepository.countByOrganization_IdAndRoleAndActiveTrue(organizationId, "TEACHER");
    Map<String, Object> genderCount = null;
    if ("ADMIN".equalsIgnoreCase(role) || "CO_ORDINATOR".equalsIgnoreCase(role)) {
      genderCount = studentGenderCount(organizationId, currentUserService.academicYearId(), null);
    }

    Map<String, Object> calendar = new LinkedHashMap<>();
    calendar.put("date", targetDate);
    List<Integer> visibleStandards = dashboardStandards(user, organizationId, currentUserService.academicYearId());
    List<Map<String, Object>> calendarEntries = plannerRepository.findPublishedIntersecting(
            organizationId, currentUserService.academicYearId(), null,
            dashboardDate.atStartOfDay(ZoneId.systemDefault()).toInstant(),
            dashboardDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().minusNanos(1))
        .stream()
        .filter(entry -> visibleStandards == null || entry.getTargetAudience() == null
            || entry.getTargetAudience().isEmpty()
            || entry.getTargetAudience().stream().anyMatch(visibleStandards::contains))
        .map(this::plannerEntry).toList();
    List<Map<String, Object>> calendarEvents = calendarEntries.stream()
        .filter(item -> "Event".equals(Objects.toString(item.get("type"), null))).toList();
    List<Map<String, Object>> calendarHolidays = calendarEntries.stream()
        .filter(item -> "Holiday".equals(Objects.toString(item.get("type"), null))).toList();
    List<Map<String, Object>> calendarAnnouncements = calendarEntries.stream()
        .filter(item -> "Announcement".equals(Objects.toString(item.get("type"), null))).toList();
    List<Map<String, Object>> calendarOthers = calendarEntries.stream()
        .filter(item -> "Other".equals(Objects.toString(item.get("type"), null))).toList();
    calendar.put("is_holiday", !calendarHolidays.isEmpty());
    calendar.put("all", calendarEntries); calendar.put("events", calendarEvents);
    calendar.put("holidays", calendarHolidays); calendar.put("announcements", calendarAnnouncements);
    calendar.put("others", calendarOthers);

    Map<String, Object> birthdays = Map.of("students", List.of(), "teachers", List.of());
    Integer academicYearId = currentUserService.academicYearId();
    if ("TEACHER".equalsIgnoreCase(role) && academicYearId != null) {
      List<Integer> assignedStandardIds = dashboardStandards(user, organizationId, academicYearId);
      studentCount = assignedStandardIds.isEmpty() ? 0
          : studentStandardRepository.findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(
              assignedStandardIds, organizationId, academicYearId).stream()
              .map(com.ellifo.backend.entity.StudentStandard::getStudent)
              .filter(student -> "ACTIVE".equalsIgnoreCase(student.getStatus()))
              .map(Student::getId).distinct().count();
    }
    Map<String, Object> studentSummary = null;
    Map<String, Object> todaysAttendance = null;
    List<Map<String, Object>> studentTimetable = List.of();
    List<Map<String, Object>> children = List.of();
    Map<String, Object> studentFeeStats = null;
    if ("TEACHER".equalsIgnoreCase(role)) {
      studentTimetable = teacherTimetable(user.getId(), academicYearId, targetDate);
    } else if ("ADMIN".equalsIgnoreCase(role) || "CO_ORDINATOR".equalsIgnoreCase(role)) {
      studentTimetable = schoolTimetable(organizationId, academicYearId, targetDate);
    }
    if ("STUDENT".equalsIgnoreCase(role)) {
      Student student = studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(
          organizationId, user.getEmail()).orElse(null);
      if (student != null) {
        studentSummary = studentSummary(student, organizationId, academicYearId);
        Integer standardId = studentStandardRepository
            .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                student.getId(), organizationId, academicYearId)
            .map(enrollment -> enrollment.getStandard().getId()).orElse(null);
        genderCount = standardId == null ? null : studentGenderCount(organizationId, academicYearId, standardId);
        todaysAttendance = todaysAttendance(student, academicYearId, targetDate);
        studentTimetable = studentTimetable(student, targetDate);
        studentFeeStats = getStudentFeeStats(organizationId, student.getId());
      }
    } else if ("PARENT".equalsIgnoreCase(role)) {
      children = familyService.studentsForCurrentUser().stream()
          .map(child -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("student", studentSummary(child, organizationId, academicYearId));
            item.put("subjects", studentSubjects(child, organizationId, academicYearId));
            item.put("todays_attendance", todaysAttendance(child, academicYearId, targetDate));
            item.put("todays_timetable", studentTimetable(child, targetDate));
            item.put("fee_stats", getStudentFeeStats(organizationId, child.getId()));
            return item;
          }).toList();
    }
    List<Map<String, Object>> dashboardSubjects = "STUDENT".equalsIgnoreCase(role)
        && studentSummary != null
        ? studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, user.getEmail())
            .map(student -> studentSubjects(student, organizationId, academicYearId)).orElse(List.of())
        : dashboardSubjects(user, organizationId, academicYearId);
    Map<String, Object> dashboardFees = studentFeeStats != null ? studentFeeStats
        : !children.isEmpty() && children.get(0).get("fee_stats") instanceof Map<?, ?> stats
            ? (Map<String, Object>) stats
            : permissionEvaluator.allows(authentication, "VIEW_FEE", false)
                ? getFeeStats(organizationId) : null;
    boolean staffRole = !"STUDENT".equalsIgnoreCase(role) && !"PARENT".equalsIgnoreCase(role);
    Map<String, Object> enquiryStats = staffRole && permissionEvaluator.allows(authentication, "VIEW_ENQUIRY", false)
        ? enquiryStats(organizationId, dashboardDate) : null;
    Map<String, Object> admissionStats = staffRole && permissionEvaluator.allows(authentication, "VIEW_ADMISSION", false)
        ? admissionStats(organizationId, academicYearId, dashboardDate) : null;
    List<Map<String, Object>> todaysExams = examsForDate(user, organizationId, academicYearId, visibleStandards, dashboardDate);
    List<Map<String, Object>> tomorrowsExams = examsForDate(user, organizationId, academicYearId, visibleStandards, dashboardDate.plusDays(1));
    Map<String, Object> homeworkDue = "PARENT".equalsIgnoreCase(role) ? null
        : homeworkDue(user, organizationId, academicYearId, visibleStandards,
        dashboardDate, "STUDENT".equalsIgnoreCase(role) && studentSummary != null
            ? studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, user.getEmail())
                .map(Student::getId).orElse(null) : null);
    List<Map<String, Object>> classDist = ("ADMIN".equalsIgnoreCase(role) || "CO_ORDINATOR".equalsIgnoreCase(role))
        ? classDistribution(organizationId, academicYearId) : List.of();
    return new DashboardResponseDto(
        role, targetDate, "STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role) ? null : studentCount,
        "STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role) ? null : teacherCount, studentTimetable,
        getAssignedSubjects(user, organizationId, academicYearId), dashboardSubjects, children, calendar,
        birthdays, birthdays, todaysExams, tomorrowsExams, dashboardFees, genderCount, classDist, studentSummary,
        todaysAttendance, enquiryStats, admissionStats, homeworkDue);
  }

  private List<Integer> dashboardStandards(User user, Integer organizationId, Integer yearId) {
    String role = Objects.toString(user.getRole(), "");
    if ("ADMIN".equalsIgnoreCase(role) || "COORDINATOR".equalsIgnoreCase(role)
        || "CO_ORDINATOR".equalsIgnoreCase(role)) return null;
    if ("TEACHER".equalsIgnoreCase(role)) {
      if (yearId == null) return List.of();
      return assignmentRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId).stream()
          .filter(row -> Objects.equals(row.getUser().getId(), user.getId()))
          .map(TeacherStandardSubject::getStandard).filter(Objects::nonNull)
          .map(Standard::getId).distinct().toList();
    }
    List<Student> scopedStudents = new ArrayList<>();
    if ("STUDENT".equalsIgnoreCase(role)) {
      studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, user.getEmail())
          .ifPresent(scopedStudents::add);
    } else if ("PARENT".equalsIgnoreCase(role)) {
      scopedStudents.addAll(familyService.studentsForCurrentUser());
    }
    if (yearId == null || scopedStudents.isEmpty()) return List.of();
    return studentStandardRepository.findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
            scopedStudents.stream().map(Student::getId).toList(), organizationId, yearId)
        .stream().map(row -> row.getStandard().getId()).distinct().toList();
  }

  private Map<String, Object> enquiryStats(Integer organizationId, LocalDate date) {
    ZoneId zone = ZoneId.systemDefault();
    Instant dayStart = date.atStartOfDay(zone).toInstant();
    Instant monthStart = date.withDayOfMonth(1).atStartOfDay(zone).toInstant();
    Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
    return Map.of("today", enquiryRepository.findAllByOrganizationId(organizationId).stream()
        .filter(row -> row.getSubmittedAt() != null && !row.getSubmittedAt().isBefore(dayStart)
            && row.getSubmittedAt().isBefore(dayEnd)).count(),
        "this_month", enquiryRepository.findAllByOrganizationId(organizationId).stream()
            .filter(row -> row.getSubmittedAt() != null && !row.getSubmittedAt().isBefore(monthStart)
                && row.getSubmittedAt().isBefore(dayEnd)).count());
  }

  private Map<String, Object> admissionStats(Integer organizationId, Integer yearId, LocalDate date) {
    ZoneId zone = ZoneId.systemDefault();
    Instant monthStart = date.withDayOfMonth(1).atStartOfDay(zone).toInstant();
    Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
    return Map.of("this_month", admissionRepository.findAllByOrganizationId(organizationId).stream()
        .filter(row -> yearId == null || Objects.equals(row.getAcademicYearId(), yearId))
        .filter(row -> row.getSubmittedAt() != null && !row.getSubmittedAt().isBefore(monthStart)
            && row.getSubmittedAt().isBefore(dayEnd)).count());
  }

  private List<Map<String, Object>> examsForDate(User user, Integer organizationId, Integer yearId,
      List<Integer> visibleStandards, LocalDate date) {
    if (yearId == null || (visibleStandards != null && visibleStandards.isEmpty())) return List.of();
    return examRepository.findAllByOrganizationIdAndAcademicYearId(organizationId, yearId).stream()
        .filter(exam -> exam.getStatus() != null
            && exam.getStatus() != com.ellifo.backend.constants.ExamStatus.DRAFT)
        .filter(exam -> visibleStandards == null || visibleStandards.contains(exam.getStandardId()))
        .filter(exam -> teacherCanViewSubject(user, organizationId, yearId,
            exam.getStandardId(), exam.getSubjectId()))
        .filter(exam -> exam.getStartDate() != null && exam.getEndDate() != null
            && !exam.getStartDate().isAfter(date) && !exam.getEndDate().isBefore(date))
        .map(exam -> {
          Map<String, Object> row = new LinkedHashMap<>();
          row.put("id", exam.getId()); row.put("title", exam.getTitle());
          row.put("exam_type", exam.getExamType() == null ? "" : exam.getExamType().name());
          row.put("start_date", exam.getStartDate()); row.put("end_date", exam.getEndDate());
          subjectRepository.findById(exam.getSubjectId()).ifPresent(subject -> row.put("Subject", Map.of(
              "id", subject.getId(), "name", subject.getName())));
          standardRepository.findById(exam.getStandardId()).ifPresent(standard -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("id", standard.getId()); value.put("class_name", standard.getClassName());
            value.put("section", standard.getSection()); value.put("stream", standard.getStream()); row.put("Standard", value);
          });
          return row;
        }).toList();
  }

  private boolean teacherCanViewSubject(User user, Integer organizationId, Integer yearId,
      Integer standardId, Integer subjectId) {
    if (!"TEACHER".equalsIgnoreCase(user.getRole())) return true;
    return assignmentRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId).stream()
        .filter(row -> Objects.equals(row.getUser().getId(), user.getId()))
        .filter(row -> row.getStandard() != null && Objects.equals(row.getStandard().getId(), standardId))
        .anyMatch(row -> row.isClassTeacher() || row.getSubject() == null
            || Objects.equals(row.getSubject().getId(), subjectId));
  }

  private Map<String, Object> homeworkDue(User user, Integer organizationId, Integer yearId,
      List<Integer> visibleStandards, LocalDate date, Integer studentId) {
    List<com.ellifo.backend.entity.Homework> visible = yearId == null
        || (visibleStandards != null && visibleStandards.isEmpty()) ? List.of()
        : homeworkRepository.findAllByOrganizationIdAndAcademicYearId(organizationId, yearId).stream()
            .filter(row -> row.getStatus() == com.ellifo.backend.constants.HomeworkStatus.PUBLISHED)
            .filter(row -> visibleStandards == null || visibleStandards.contains(row.getStandardId()))
            .filter(row -> teacherCanViewSubject(user, organizationId, yearId,
                row.getStandardId(), row.getSubjectId()))
            .toList();
    return Map.of("today", homeworkBucket(visible, date, studentId),
        "tomorrow", homeworkBucket(visible, date.plusDays(1), studentId));
  }

  private Map<String, Object> homeworkBucket(List<com.ellifo.backend.entity.Homework> homework,
      LocalDate date, Integer studentId) {
    List<com.ellifo.backend.entity.Homework> due = homework.stream()
        .filter(row -> row.getDueDate() != null && date.equals(row.getDueDate().toLocalDate())).toList();
    long submitted = due.stream().mapToLong(row -> studentId == null
        ? homeworkSubmissionRepository.findAllByHomeworkId(row.getId()).size()
        : homeworkSubmissionRepository.findByHomeworkIdAndStudentId(row.getId(), studentId).isPresent() ? 1L : 0L).sum();
    long total = due.size();
    return Map.of("total", total, "submitted", submitted, "pending", Math.max(0, total - submitted));
  }

  private Map<String, Object> studentGenderCount(
      Integer organizationId, Integer academicYearId, Integer standardId) {
    List<Student> students = standardId != null && academicYearId != null
        ? studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            standardId, organizationId, academicYearId).stream()
                .map(com.ellifo.backend.entity.StudentStandard::getStudent).toList()
        : academicYearId != null
            ? studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(
                organizationId, academicYearId).stream()
                    .map(com.ellifo.backend.entity.StudentStandard::getStudent).toList()
            : List.of();
    if (students.isEmpty()) {
      students = studentRepository.findAllByOrganization_IdAndStatusIgnoreCase(organizationId, "ACTIVE");
    }
    long male = 0;
    long female = 0;
    long other = 0;
    for (Student student : students) {
      if (!"ACTIVE".equalsIgnoreCase(student.getStatus())) continue;
      String gender = Objects.toString(student.getGender(), "").trim();
      if ("male".equalsIgnoreCase(gender)) male++;
      else if ("female".equalsIgnoreCase(gender)) female++;
      else other++;
    }
    return Map.of("male", male, "female", female, "other", other);
  }

  private List<Map<String, Object>> classDistribution(Integer organizationId, Integer yearId) {
    if (yearId == null) return List.of();
    List<Standard> standards = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId);
    List<Map<String, Object>> result = new ArrayList<>();
    for (Standard standard : standards) {
      int count = studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
          standard.getId(), organizationId, yearId).size();
      if (count > 0) {
        String label = (standard.getClassName() == null ? "" : standard.getClassName())
            + (standard.getSection() != null && !standard.getSection().isBlank() ? " - " + standard.getSection() : "");
        result.add(Map.of("standard_id", standard.getId(), "name", label.trim(), "count", count));
      }
    }
    return result;
  }

  private List<Map<String, Object>> schoolTimetable(Integer organizationId, Integer yearId, String date) {
    if (yearId == null) return List.of();
    List<Integer> standardIds = standardRepository.findAllByOrganization_IdAndAcademicYear_Id(
            organizationId, yearId).stream().map(Standard::getId).toList();
    if (standardIds.isEmpty()) return List.of();
    return timetableRows(timetableService.byStandard(standardIds,
        new com.ellifo.backend.dto.TimetableQueryDto(yearId, date, null, null, null, false, null, null)).data());
  }

  private List<Map<String, Object>> teacherTimetable(Integer teacherId, Integer yearId, String date) {
    if (yearId == null) return List.of();
    return timetableRows(timetableService.byTeacher(List.of(teacherId),
        new com.ellifo.backend.dto.TimetableQueryDto(yearId, date, null, null, null, false, null, null)).data());
  }

  private List<Map<String, Object>> timetableRows(List<com.ellifo.backend.dto.TimetableResponseDto> rows) {
    return rows.stream().map(row -> {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", row.id()); item.put("organization_id", row.organizationId());
      item.put("academic_year_id", row.academicYearId()); item.put("standard_id", row.standardId());
      item.put("subject_id", row.subjectId()); item.put("user_id", row.userId());
      item.put("specific_date", row.specificDate()); item.put("day_of_week", row.dayOfWeek());
      item.put("start_time", row.startTime()); item.put("end_time", row.endTime());
      item.put("period_name", row.periodName()); item.put("type", row.type());
      item.put("room_info", row.roomInfo()); item.put("is_active", row.active());
      item.put("override_of_id", row.overrideOfId()); item.put("override_date", row.overrideDate());
      item.put("is_cancelled", row.cancelled()); item.put("Standard", row.standard());
      item.put("Subject", row.subject()); item.put("User", row.user());
      return item;
    }).toList();
  }

  private Map<String, Object> plannerEntry(com.ellifo.backend.entity.AcademicPlanner planner) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("id", planner.getId()); item.put("organization_id", planner.getOrganization().getId());
    item.put("created_by", planner.getCreator() == null ? 0 : planner.getCreator().getId());
    item.put("type", planner.getType()); item.put("title", planner.getTitle()); item.put("body", planner.getBody());
    item.put("start_date", planner.getStartDate()); item.put("end_date", planner.getEndDate());
    item.put("location", planner.getLocation()); item.put("priority", planner.getPriority());
    item.put("status", planner.getStatus()); item.put("attachments", planner.getAttachments() == null ? List.of() : planner.getAttachments());
    item.put("is_recurring", planner.isRecurring()); item.put("recurrence_rule", planner.getRecurrenceRule());
    item.put("target_audience", planner.getTargetAudience() == null ? List.of() : planner.getTargetAudience());
    item.put("color_code", planner.getColorCode() == null ? "#4F46E5" : planner.getColorCode());
    item.put("created_at", planner.getCreatedAt()); item.put("updated_at", planner.getUpdatedAt());
    item.put("creator_name", planner.getCreator() == null ? null : planner.getCreator().getFirstName()
        + " " + planner.getCreator().getLastName());
    item.put("creator_avatar", planner.getCreator() == null ? null : planner.getCreator().getAvatarUrl());
    return item;
  }

  private Map<String, Object> getStudentFeeStats(Integer organizationId, Integer studentId) {
    List<com.ellifo.backend.entity.StudentFee> fees = studentFeeRepository
        .findAllByOrganization_IdAndStudent_Id(organizationId, studentId);
    List<com.ellifo.backend.entity.FeePayment> payments = feePaymentRepository
        .findAllByOrganization_IdAndStudentFee_Student_Id(organizationId, studentId);
    return Map.of("overview", feeOverview(fees), "collection", feeCollection(payments));
  }

  private List<Map<String, Object>> studentTimetable(Student student, String date) {
    return timetableService.byStudent(student.getId(), date).data().stream().map(row -> {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", row.id()); item.put("organization_id", row.organizationId());
      item.put("academic_year_id", row.academicYearId()); item.put("standard_id", row.standardId());
      item.put("subject_id", row.subjectId()); item.put("user_id", row.userId());
      item.put("specific_date", row.specificDate()); item.put("day_of_week", row.dayOfWeek());
      item.put("start_time", row.startTime()); item.put("end_time", row.endTime());
      item.put("period_name", row.periodName()); item.put("type", row.type());
      item.put("room_info", row.roomInfo()); item.put("is_active", row.active());
      item.put("override_of_id", row.overrideOfId()); item.put("override_date", row.overrideDate());
      item.put("is_cancelled", row.cancelled()); item.put("Standard", row.standard());
      item.put("Subject", row.subject()); item.put("User", row.user());
      return item;
    }).toList();
  }

  private Map<String, Object> studentSummary(Student student, Integer organizationId, Integer yearId) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", student.getId());
    result.put("name", (Objects.toString(student.getFirstName(), "") + " "
        + Objects.toString(student.getLastName(), "")).trim());
    result.put("roll_number", student.getRollNumber());
    var enrollment = yearId == null ? java.util.Optional.<com.ellifo.backend.entity.StudentStandard>empty()
        : studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
            student.getId(), organizationId, yearId);
    result.put("standard", enrollment.map(row -> Map.<String, Object>of(
        "id", row.getStandard().getId(), "class_name", row.getStandard().getClassName(),
        "section", Objects.toString(row.getStandard().getSection(), ""),
        "stream", Objects.toString(row.getStandard().getStream(), ""))).orElse(null));
    return result;
  }

  private List<Map<String, Object>> studentSubjects(Student student, Integer organizationId, Integer yearId) {
    var enrollment = yearId == null ? java.util.Optional.<com.ellifo.backend.entity.StudentStandard>empty()
        : studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
            student.getId(), organizationId, yearId);
    if (enrollment.isEmpty()) return List.of();
    return subjectRepository.findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
            organizationId, enrollment.get().getStandard().getId(), yearId).stream()
        .map(subject -> {
          Map<String, Object> item = new LinkedHashMap<>();
          item.put("id", subject.getId()); item.put("name", subject.getName());
          item.put("code", subject.getCode()); item.put("standard_id", subject.getStandard().getId());
          item.put("academic_year_id", yearId); return item;
        }).toList();
  }

  private Map<String, Object> todaysAttendance(Student student, Integer yearId, String dateText) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("date", dateText); result.put("marked", false);
    result.put("status", "NOT_MARKED"); result.put("reason", null);
    if (yearId == null) return result;
    LocalDate date = LocalDate.parse(dateText);
    attendanceRepository.findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
            currentOrganizationId(), student.getId(), yearId).stream()
        .filter(row -> date.equals(row.getAttendanceDate())).findFirst().ifPresent(row -> {
          result.put("marked", true); result.put("status", row.isPresent() ? "PRESENT" : "ABSENT");
          result.put("reason", row.getReason());
        });
    return result;
  }

  private List<Map<String, Object>> getSubjects(Integer organizationId) {
    Integer academicYearId = currentUserService.academicYearId();
    if (academicYearId == null) return List.of();
    return subjectRepository
        .findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId)
        .stream()
        .map(
            subject -> {
              Map<String, Object> data = new LinkedHashMap<>();
              data.put("id", subject.getId());
              data.put("organization_id", organizationId);
              data.put(
                  "standard_id",
                  subject.getStandard() == null ? null : subject.getStandard().getId());
              data.put(
                  "academic_year_id",
                  subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId());
              data.put("name", subject.getName());
              data.put("code", subject.getCode());
              data.put("description", subject.getDescription());
              data.put("is_active", subject.isActive());
              data.put("is_elective", subject.isElective());
              return data;
            })
        .toList();
  }

  private List<Map<String, Object>> dashboardSubjects(User user, Integer organizationId, Integer yearId) {
    String role = Objects.toString(user.getRole(), "");
    if ("PARENT".equalsIgnoreCase(role) || yearId == null) return List.of();
    if (!"TEACHER".equalsIgnoreCase(role)) return getSubjects(organizationId);
    return assignmentRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId).stream()
        .filter(row -> Objects.equals(row.getUser().getId(), user.getId()))
        .map(TeacherStandardSubject::getSubject).filter(Objects::nonNull)
        .distinct().map(subject -> {
          Map<String, Object> data = new LinkedHashMap<>();
          data.put("id", subject.getId()); data.put("organization_id", organizationId);
          data.put("standard_id", subject.getStandard() == null ? null : subject.getStandard().getId());
          data.put("academic_year_id", subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId());
          data.put("name", subject.getName()); data.put("code", subject.getCode());
          data.put("description", subject.getDescription()); data.put("is_active", subject.isActive());
          data.put("is_elective", subject.isElective()); return data;
        }).toList();
  }

  private Integer currentOrganizationId() {
    return currentUserService.organizationId();
  }

  private List<Map<String, Object>> getAssignedSubjects(User currentUser, Integer organizationId, Integer yearId) {
    boolean schoolWide =
        "ADMIN".equalsIgnoreCase(currentUser.getRole())
            || "COORDINATOR".equalsIgnoreCase(currentUser.getRole())
            || "CO_ORDINATOR".equalsIgnoreCase(currentUser.getRole());

    List<Map<String, Object>> result = new ArrayList<>();
    List<TeacherStandardSubject> assignments = yearId == null ? List.of()
        : assignmentRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId);
    for (TeacherStandardSubject assignment : assignments) {
      if (!schoolWide && !Objects.equals(assignment.getUser().getId(), currentUser.getId())) {
        continue;
      }
      result.add(assignmentDashboardRow(assignment, organizationId));
    }
    return result;
  }

  /** Shapes one visible assignment with its class, subject, and teacher contact details. */
  private Map<String, Object> assignmentDashboardRow(
      TeacherStandardSubject assignment, Integer organizationId) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("id", assignment.getId());
    data.put("user_id", assignment.getUser().getId());
    data.put("organization_id", organizationId);
    data.put("type", assignment.getType());
    data.put("academic_year_id", assignment.getAcademicYear() == null
        ? null : assignment.getAcademicYear().getId());
    data.put("standard_id", assignment.getStandard() == null
        ? null : assignment.getStandard().getId());
    data.put("subject_id", assignment.getSubject() == null
        ? null : assignment.getSubject().getId());
    data.put("class_teacher", assignment.isClassTeacher());
    addAssignmentStandard(data, assignment.getStandard());
    addAssignmentSubject(data, assignment.getSubject());
    addAssignmentTeacher(data, assignment.getUser());
    return data;
  }

  private void addAssignmentStandard(Map<String, Object> data, Standard standard) {
    if (standard == null) return;
    data.put("Standard", Map.of(
        "id", standard.getId(),
        "class_name", standard.getClassName(),
        "section", Objects.toString(standard.getSection(), ""),
        "stream", Objects.toString(standard.getStream(), "")));
  }

  private void addAssignmentSubject(Map<String, Object> data, Subject subject) {
    if (subject == null) return;
    Map<String, Object> subjectData = new LinkedHashMap<>();
    subjectData.put("id", subject.getId());
    subjectData.put("name", subject.getName());
    subjectData.put("code", subject.getCode());
    data.put("Subject", subjectData);
  }

  private void addAssignmentTeacher(Map<String, Object> data, User teacher) {
    if (teacher == null) return;
    Map<String, Object> teacherData = new LinkedHashMap<>();
    teacherData.put("id", teacher.getId());
    teacherData.put("first_name", teacher.getFirstName());
    teacherData.put("last_name", teacher.getLastName());
    teacherData.put("email", teacher.getEmail());
    teacherData.put("phone", teacher.getPhone());
    data.put("User", teacherData);
  }

  private Map<String, Object> getFeeStats(Integer organizationId) {
    List<com.ellifo.backend.entity.StudentFee> fees =
        studentFeeRepository.findAllByOrganization_Id(organizationId);
    List<com.ellifo.backend.entity.FeePayment> payments =
        feePaymentRepository.findAllByOrganization_Id(organizationId);
    return Map.of(
        "overview", feeOverview(fees),
        "collection", feeCollection(payments));
  }

  private Map<String, Object> feeOverview(List<com.ellifo.backend.entity.StudentFee> fees) {
    BigDecimal billed = fees.stream()
        .map(fee -> fee.getCustomAmount() == null ? fee.getTotalAmount() : fee.getCustomAmount())
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal collected = fees.stream()
        .map(com.ellifo.backend.entity.StudentFee::getPaidAmount)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal pending = fees.stream()
        .filter(fee -> fee.getStatus() == com.ellifo.backend.entity.StudentFeeStatus.pending
            || fee.getStatus() == com.ellifo.backend.entity.StudentFeeStatus.partial)
        .map(com.ellifo.backend.entity.StudentFee::getBalanceAmount)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal overdue = fees.stream()
        .filter(fee -> fee.getStatus() == com.ellifo.backend.entity.StudentFeeStatus.overdue)
        .map(com.ellifo.backend.entity.StudentFee::getBalanceAmount)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    return Map.of("total_billed", billed, "total_collected", collected,
        "total_pending", pending, "total_overdue", overdue);
  }

  private Map<String, Object> feeCollection(List<com.ellifo.backend.entity.FeePayment> payments) {
    LocalDate today = LocalDate.now();
    YearMonth month = YearMonth.now();
    BigDecimal todayTotal = payments.stream()
        .filter(payment -> today.equals(payment.getPaymentDate()))
        .map(com.ellifo.backend.entity.FeePayment::getAmount)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal monthTotal = payments.stream()
        .filter(payment -> payment.getPaymentDate() != null
            && YearMonth.from(payment.getPaymentDate()).equals(month))
        .map(com.ellifo.backend.entity.FeePayment::getAmount)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);

    List<Map<String, Object>> monthlyTrend = new ArrayList<>();
    for (int i = 5; i >= 0; i--) {
      YearMonth ym = month.minusMonths(i);
      BigDecimal sum = payments.stream()
          .filter(payment -> payment.getPaymentDate() != null
              && YearMonth.from(payment.getPaymentDate()).equals(ym))
          .map(com.ellifo.backend.entity.FeePayment::getAmount)
          .filter(Objects::nonNull)
          .reduce(BigDecimal.ZERO, BigDecimal::add);
      String monthLabel = ym.getMonth().name().substring(0, 3) + " " + ym.getYear();
      monthlyTrend.add(Map.of("month", monthLabel, "total", sum));
    }
    return Map.of(
        "today", Map.of("total", todayTotal),
        "this_month", Map.of("total", monthTotal),
        "monthly_trend", monthlyTrend);
  }
}
