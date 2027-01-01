package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AttendanceResponseDto;
import com.ellifo.backend.dto.AttendanceBulkMarkDto;
import com.ellifo.backend.dto.AttendanceUpdateRequestDto;
import com.ellifo.backend.dto.SubjectAttendanceUpdateRequestDto;
import com.ellifo.backend.dto.SubjectAttendanceRangeFilterDto;
import com.ellifo.backend.dto.AttendanceClassReportQueryDto;
import com.ellifo.backend.dto.AttendanceDeleteFilterDto;
import com.ellifo.backend.dto.AttendanceRangeFilterDto;
import com.ellifo.backend.dto.MonthlyAttendanceMatrixFilterDto;
import com.ellifo.backend.dto.SubjectAttendanceDeleteFilterDto;
import com.ellifo.backend.entity.Attendance;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.SubjectAttendance;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.SubjectAttendanceRepository;
import jakarta.persistence.EntityManager;
import com.ellifo.backend.security.RequiresPermission;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AttendanceService {
  private void requireAttendanceScope(String action, Integer standardId) {
    if ("ADMIN".equalsIgnoreCase(currentUserService.role())) return;
    var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
    String scope = new com.ellifo.backend.security.PermissionEvaluator().classSubjectScope(auth, action, "ATTENDANCE");
    if (scope == null || "OWN".equals(scope) || standardId == null || !standardService.listForUser(currentUserService.userId()).data().stream().anyMatch(c -> c.id().equals(standardId)))
      throw new org.springframework.security.access.AccessDeniedException("Class is outside your attendance access");
  }
  private final AttendanceRepository attendanceRepository;
  private final SubjectAttendanceRepository subjectAttendanceRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final StudentRepository studentRepository;
  private final StandardRepository standardRepository;
  private final CurrentUserService currentUserService;
  private final EntityManager entityManager;
  private final NotificationEventPublisher notificationEvents;
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final UserService userService;

  public AttendanceService(
      AttendanceRepository attendanceRepository,
      SubjectAttendanceRepository subjectAttendanceRepository,
      StudentStandardRepository studentStandardRepository,
      StudentRepository studentRepository,
      StandardRepository standardRepository,
      CurrentUserService currentUserService,
      EntityManager entityManager,
      NotificationEventPublisher notificationEvents,
      StandardService standardService,
      SubjectService subjectService,
      UserService userService) {
    this.attendanceRepository = attendanceRepository;
    this.subjectAttendanceRepository = subjectAttendanceRepository;
    this.studentStandardRepository = studentStandardRepository;
    this.studentRepository = studentRepository;
    this.standardRepository = standardRepository;
    this.currentUserService = currentUserService;
    this.entityManager = entityManager;
    this.notificationEvents = notificationEvents;
    this.standardService = standardService;
    this.subjectService = subjectService;
    this.userService = userService;
  }

  /**
   * Returns the class attendance matrix with per-student rates and calendar day
   * markers.
   */
  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> monthlyMatrix(MonthlyAttendanceMatrixFilterDto filter, Integer yearId) {
    Integer organizationId = currentUserService.organizationId();
    Integer standardId = filter.standardId();
    requireAttendanceScope("VIEW", standardId);
    YearMonth month = YearMonth.of(filter.year(), filter.month());
    LocalDate first = month.atDay(1);
    LocalDate last = month.atEndOfMonth();
    int workingDayCount = countWorkingDays(month);
    List<Attendance> records = attendanceRepository
        .findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetween(
            organizationId, standardId, yearId, first, last);
    Map<Integer, Map<Integer, String>> markedDays = markedDaysByStudent(records);
    MonthlyStudentRows studentRows = monthlyStudentRows(
        standardId, organizationId, yearId, month, markedDays);
    Map<String, Object> matrix = monthlyMatrixResponse(
        standardId, yearId, filter, month, workingDayCount, studentRows.students(), studentRows.summary());
    return ApiResponseDto.success("Monthly attendance matrix retrieved successfully", matrix)
        .withExtra("count", studentRows.students().size());
  }

  /**
   * Counts weekdays for the calendar header; weekends display as holidays in each
   * row.
   */
  private int countWorkingDays(YearMonth month) {
    LocalDate first = month.atDay(1);
    return (int) first.datesUntil(month.atEndOfMonth().plusDays(1))
        .filter(date -> date.getDayOfWeek() != DayOfWeek.SATURDAY
            && date.getDayOfWeek() != DayOfWeek.SUNDAY)
        .count();
  }

  /**
   * Indexes the single attendance query by student and day for constant-time row
   * rendering.
   */
  private Map<Integer, Map<Integer, String>> markedDaysByStudent(List<Attendance> records) {
    Map<Integer, Map<Integer, String>> marksByStudent = new LinkedHashMap<>();
    for (Attendance record : records) {
      marksByStudent
          .computeIfAbsent(record.getStudent().getId(), ignored -> new LinkedHashMap<>())
          .put(record.getAttendanceDate().getDayOfMonth(), record.isPresent() ? "P" : "A");
    }
    return marksByStudent;
  }

  /**
   * Builds the ordered student rows and accumulates the class-level counts in one
   * pass.
   */
  private MonthlyStudentRows monthlyStudentRows(
      Integer standardId,
      Integer organizationId,
      Integer yearId,
      YearMonth month,
      Map<Integer, Map<Integer, String>> marksByStudent) {
    List<Map<String, Object>> students = new ArrayList<>();
    MonthlyMatrixSummary summary = new MonthlyMatrixSummary();
    List<StudentStandard> enrollments = studentStandardRepository
        .findAllByStandard_IdAndOrganization_IdAndAcademicYear_IdOrderByStudent_RollNumberAsc(
            standardId, organizationId, yearId);
    for (StudentStandard enrollment : enrollments) {
      var student = enrollment.getStudent();
      students.add(monthlyStudentRow(
          student, month, marksByStudent.getOrDefault(student.getId(), Map.of()), summary));
    }
    return new MonthlyStudentRows(students, summary);
  }

  /**
   * Adds the student's attendance totals to the class summary while building the
   * response row.
   */
  private Map<String, Object> monthlyStudentRow(
      Student student,
      YearMonth month,
      Map<Integer, String> marks,
      MonthlyMatrixSummary summary) {
    int present = (int) marks.values().stream().filter("P"::equals).count();
    int absent = (int) marks.values().stream().filter("A"::equals).count();
    int recorded = present + absent;
    Double percentage = recorded == 0 ? null : present * 100.0 / recorded;
    boolean defaulter = percentage != null && percentage < 75.0;
    boolean exemplary = percentage != null && percentage >= 100.0;
    summary.add(percentage, present, absent, defaulter, exemplary);

    Map<String, Object> row = new LinkedHashMap<>();
    row.put("student_id", student.getId());
    row.put("name", (student.getFirstName() + " " + student.getLastName()).trim());
    row.put("roll_number", student.getRollNumber());
    row.put("days", monthlyDayMarks(month, marks));
    row.put("present_count", present);
    row.put("absent_count", absent);
    row.put("working_days", recorded);
    row.put("percentage", percentage);
    row.put("is_defaulter", defaulter);
    row.put("is_exemplary", exemplary);
    return row;
  }

  /**
   * Keeps weekends visible in the calendar as H while leaving unmarked weekdays
   * empty.
   */
  private Map<String, Object> monthlyDayMarks(YearMonth month, Map<Integer, String> marks) {
    Map<String, Object> days = new LinkedHashMap<>();
    for (int day = 1; day <= month.lengthOfMonth(); day++) {
      LocalDate date = month.atDay(day);
      days.put(String.valueOf(day), isWeekend(date) ? "H" : marks.get(day));
    }
    return days;
  }

  private boolean isWeekend(LocalDate date) {
    return date.getDayOfWeek() == DayOfWeek.SATURDAY
        || date.getDayOfWeek() == DayOfWeek.SUNDAY;
  }

  /**
   * Combines calendar metadata, aggregate counts, and the student rows into the
   * API payload.
   */
  private Map<String, Object> monthlyMatrixResponse(
      Integer standardId,
      Integer yearId,
      MonthlyAttendanceMatrixFilterDto filter,
      YearMonth month,
      int workingDayCount,
      List<Map<String, Object>> students,
      MonthlyMatrixSummary summary) {
    Map<String, Object> matrix = new LinkedHashMap<>();
    matrix.put("standard_id", standardId);
    matrix.put("academic_year_id", yearId);
    matrix.put("month", filter.month());
    matrix.put("year", filter.year());
    matrix.put("days_in_month", month.lengthOfMonth());
    matrix.put("working_days", workingDayCount);
    matrix.put("calendar_working_days", workingDayCount);
    matrix.put("class_average", summary.average());
    matrix.put("total_present_days", summary.totalPresent);
    matrix.put("total_absent_days", summary.totalAbsent);
    matrix.put("defaulter_count", summary.defaulters);
    matrix.put("exemplary_count", summary.exemplary);
    matrix.put("holidays", List.of());
    matrix.put("students", students);
    return matrix;
  }

  /**
   * Accumulates class totals without issuing extra database reads per student.
   */
  private static final class MonthlyMatrixSummary {
    private final List<Double> percentages = new ArrayList<>();
    private int totalPresent;
    private int totalAbsent;
    private int defaulters;
    private int exemplary;

    private void add(Double percentage, int present, int absent, boolean defaulter, boolean topAttendance) {
      if (percentage != null)
        percentages.add(percentage);
      totalPresent += present;
      totalAbsent += absent;
      if (defaulter)
        defaulters++;
      if (topAttendance)
        exemplary++;
    }

    private Double average() {
      return percentages.isEmpty()
          ? null
          : percentages.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }
  }

  private record MonthlyStudentRows(
      List<Map<String, Object>> students, MonthlyMatrixSummary summary) {
  }

  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> classAttendance(AttendanceRangeFilterDto filter) {
    Integer organizationId = currentUserService.organizationId();
    LocalDate[] range = { filter.startDate(), filter.endDate() };
    Integer requestedStandardId = filter.standardId();
    var visibleClasses = standardService.listForUser(currentUserService.userId()).data().stream()
        .map(com.ellifo.backend.dto.StandardResponseDto::id).collect(Collectors.toSet());
    if (requestedStandardId != null && !visibleClasses.contains(requestedStandardId))
      throw new org.springframework.security.access.AccessDeniedException("Class is outside your attendance access");
    if (requestedStandardId != null) {
      return toAttendanceListResponse(
          attendanceRepository
              .findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                  organizationId, requestedStandardId,
                  academicYearId(filter.academicYearId(), organizationId), range[0], range[1])
              .stream()
              .map(this::attendanceMap)
              .toList());
    }
    List<Attendance> attendances = attendanceRepository
        .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            organizationId, academicYearId(filter.academicYearId(), organizationId), range[0], range[1]);
    return toAttendanceListResponse(attendances.stream()
        .filter(a -> a.getStandard() != null && visibleClasses.contains(a.getStandard().getId()))
        .map(this::attendanceMap).toList());
  }

  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> subjectAttendance(SubjectAttendanceRangeFilterDto filter) {
    Integer organizationId = currentUserService.organizationId();
    Integer yearId = academicYearId(filter.academicYearId(), organizationId);
    LocalDate[] range = { filter.startDate(), filter.endDate() };
    Integer standardId = filter.standardId();
    requireAttendanceScope("VIEW", standardId);
    Integer subjectId = filter.subjectId();
    boolean visibleClass = standardService.listForUser(currentUserService.userId()).data().stream()
        .anyMatch(c -> c.id().equals(standardId));
    if (!visibleClass)
      throw new org.springframework.security.access.AccessDeniedException("Class is outside your attendance access");
    var subject = subjectService.requireInOrganization(subjectId, organizationId);
    if (subject.getStandard() == null || !standardId.equals(subject.getStandard().getId())) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Subject was not found in this class");
    }
    Integer slot = filter.slot();
    List<SubjectAttendance> attendances = subjectAttendanceRepository
        .findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            organizationId, standardId, subjectId,
            academicYearId(filter.academicYearId(), organizationId), range[0], range[1]);
    if (slot != null)
      attendances = attendances.stream().filter(row -> slot.equals(row.getSlot())).toList();
    return toAttendanceListResponse(attendances.stream().map(this::subjectAttendanceMap).toList());
  }

  @RequiresPermission(value = "ADD_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> bulkMark(AttendanceBulkMarkDto request) {
    requireAttendanceScope("ADD", request.standardId());
    Integer organizationId = currentUserService.organizationId();
    Integer standardId = request.standardId();
    LocalDate attendanceDate = request.attendanceDate();
    var standard = standardService.reference(standardId);
    Integer yearId = requireCurrentAcademicYearId();
    Map<Integer, Student> enrolledStudents = enrolledStudents(standardId, organizationId, yearId);
    Map<Integer, Attendance> existing = existingAttendance(
        organizationId, standardId, yearId, attendanceDate);
    Organization organization = entityManager.getReference(Organization.class, organizationId);
    AcademicYear academicYear = entityManager.getReference(AcademicYear.class, yearId);
    List<Attendance> toSave = prepareAttendanceRecords(
        request, enrolledStudents, existing, organization, standard, academicYear, attendanceDate);
    List<Attendance> saved = attendanceRepository.saveAll(toSave);
    List<Integer> absentStudentIds = saved.stream()
        .filter(row -> !row.isPresent()).map(row -> row.getStudent().getId()).toList();
    if (!absentStudentIds.isEmpty())
      notificationEvents.publish(NotificationEvent.of(
          "attendance_absent", organizationId, currentUserService.userId(), null,
          "Student absent notification",
          "A student was marked absent on " + attendanceDate + ".",
          "ABSENT", absentStudentIds, List.of(), List.of(), yearId));
    return attendanceBulkMarkResponse(standardId, attendanceDate, saved);
  }

  /**
   * Builds an index used by the bulk operation to validate enrollment without
   * per-student reads.
   */
  private Map<Integer, Student> enrolledStudents(Integer standardId, Integer organizationId, Integer yearId) {
    Map<Integer, Student> students = new HashMap<>();
    for (StudentStandard enrollment : studentStandardRepository
        .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(standardId, organizationId, yearId)) {
      students.put(enrollment.getStudent().getId(), enrollment.getStudent());
    }
    return students;
  }

  /**
   * Loads existing rows once so bulk marking updates matching rows and inserts
   * the rest.
   */
  private Map<Integer, Attendance> existingAttendance(
      Integer organizationId, Integer standardId, Integer yearId, LocalDate attendanceDate) {
    Map<Integer, Attendance> existing = new HashMap<>();
    for (Attendance attendance : attendanceRepository
        .findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetween(
            organizationId, standardId, yearId, attendanceDate, attendanceDate)) {
      existing.put(attendance.getStudent().getId(), attendance);
    }
    return existing;
  }

  /**
   * Validates the submitted student set and prepares all rows for one repository
   * batch save.
   */
  private List<Attendance> prepareAttendanceRecords(
      AttendanceBulkMarkDto request,
      Map<Integer, Student> enrolledStudents,
      Map<Integer, Attendance> existing,
      Organization organization,
      Standard standard,
      AcademicYear academicYear,
      LocalDate attendanceDate) {
    Set<Integer> submitted = new java.util.HashSet<>();
    List<Attendance> attendanceRecords = new ArrayList<>();
    Integer userId = currentUserService.userId();
    for (AttendanceBulkMarkDto.AttendanceMarkItemDto item : request.attendanceRecords()) {
      if (!submitted.add(item.studentId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Duplicate student_id in attendanceRecords: " + item.studentId());
      }
      Student student = enrolledStudents.get(item.studentId());
      if (student == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Student " + item.studentId() + " is not enrolled in this class for the current academic year");
      }
      Attendance attendance = existing.getOrDefault(item.studentId(), new Attendance());
      attendance.setStudent(student);
      attendance.setOrganization(organization);
      attendance.setStandard(standard);
      attendance.setAcademicYear(academicYear);
      attendance.setAttendanceDate(attendanceDate);
      attendance.setPresent(item.present());
      attendance.setReason(item.reason() == null || item.reason().isBlank() ? null : item.reason().trim());
      attendance.setMarkedBy(String.valueOf(userId));
      if (attendance.getCreatedAt() == null)
        attendance.setCreatedAt(java.time.Instant.now());
      attendance.setUpdatedAt(java.time.Instant.now());
      attendanceRecords.add(attendance);
    }
    return attendanceRecords;
  }

  /**
   * Requires a current academic year before querying or writing attendance rows.
   */
  private Integer requireCurrentAcademicYearId() {
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A current academic year must be configured");
    }
    return yearId;
  }

  /**
   * Returns the attendance API payload for the rows written by the batch
   * operation.
   */
  private ApiResponseDto<?> attendanceBulkMarkResponse(
      Integer standardId, LocalDate attendanceDate, List<Attendance> saved) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("standard_id", standardId);
    data.put("attendance_date", attendanceDate);
    data.put("saved_count", saved.size());
    data.put("attendance_records", saved.stream().map(this::attendanceMap).toList());
    return ApiResponseDto.success("Attendance marked successfully", data)
        .withExtra("count", saved.size());
  }

  @RequiresPermission(value = "DELETE_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> deleteAttendanceByClassDate(AttendanceDeleteFilterDto filter) {
    requireAttendanceScope("DELETE", filter.standardId());
    long deleted = attendanceRepository
        .deleteAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDate(
            currentUserService.organizationId(), filter.standardId(), currentUserService.academicYearId(),
            filter.date());
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("standard_id", filter.standardId());
    data.put("date", filter.date());
    data.put("deleted_count", deleted);
    return singleResponse("Attendance deleted successfully", data);
  }

  @RequiresPermission(value = "EDIT_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> updateAttendance(Integer attendanceId, AttendanceUpdateRequestDto request) {
    Attendance attendance = attendance(attendanceId);
    requireAttendanceScope("EDIT", attendance.getStandard().getId());
    attendance.setPresent(request.present());
    attendance.setReason(request.reason());
    attendance.setMarkedBy(String.valueOf(currentUserService.userId()));
    attendance.setUpdatedAt(java.time.Instant.now());
    return singleResponse(
        "Attendance updated successfully", attendanceMap(attendanceRepository.save(attendance)));
  }

  @RequiresPermission(value = "DELETE_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> deleteAttendance(Integer attendanceId) {
    Attendance attendance = attendance(attendanceId);
    requireAttendanceScope("DELETE", attendance.getStandard().getId());

    attendanceRepository.delete(attendance);
    return singleResponse("Attendance deleted successfully", Map.of("id", attendanceId));
  }

  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> getAttendance(Integer attendanceId) {
    Attendance attendance = attendance(attendanceId);
    requireAttendanceScope("VIEW", attendance.getStandard().getId());

    return singleResponse("Attendance retrieved successfully", attendanceMap(attendance));
  }

  @RequiresPermission("VIEW_ATTENDANCE")
  @Transactional(readOnly = true)
  public ApiResponseDto<?> dailySummary(LocalDate date) {
    Integer organizationId = currentUserService.organizationId();
    LocalDate targetDate = date == null ? LocalDate.now() : date;
    List<Attendance> rows = attendanceRepository.findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDate(
        organizationId, currentUserService.academicYearId(), targetDate);
    long present = rows.stream().filter(Attendance::isPresent).count();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("date", targetDate);
    data.put("total_students", rows.size());
    data.put("present_count", present);
    data.put("absent_count", rows.size() - present);
    data.put("attendance_percentage", rows.isEmpty() ? 0.0 : present * 100.0 / rows.size());
    return singleResponse("Daily attendance summary retrieved successfully", data);
  }

  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> attendanceByClassName(String className, LocalDate date) {
    Integer organizationId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    List<Integer> standardIds = classStandardIds(className, organizationId, yearId).stream().filter(id -> {
      try { requireAttendanceScope("VIEW", id); return true; } catch (org.springframework.security.access.AccessDeniedException denied) { return false; }
    }).toList();
    LocalDate targetDate = date == null ? LocalDate.now() : date;
    List<Attendance> rows = standardIds.isEmpty()
        ? List.of()
        : attendanceRepository
            .findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                organizationId, standardIds, yearId, targetDate, targetDate);
    return toAttendanceListResponse(rows.stream().map(this::attendanceMap).toList());
  }

  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> classAttendanceReport(
      String className, AttendanceClassReportQueryDto query) {
    Integer organizationId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    List<Integer> standardIds = classStandardIds(className, organizationId, yearId).stream().filter(id -> {
      try { requireAttendanceScope("VIEW", id); return true; } catch (org.springframework.security.access.AccessDeniedException denied) { return false; }
    }).toList();
    LocalDate start = query.startDate() == null
        ? LocalDate.of(LocalDate.now().getYear(), 1, 1)
        : query.startDate();
    LocalDate end = query.endDate() == null ? LocalDate.now() : query.endDate();
    List<Attendance> rows = standardIds.isEmpty()
        ? List.of()
        : attendanceRepository
            .findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                organizationId, standardIds, yearId, start, end);
    List<Map<String, Object>> students = rows.stream()
        .collect(
            Collectors.groupingBy(
                row -> row.getStudent().getId(), LinkedHashMap::new, Collectors.toList()))
        .values()
        .stream()
        .map(
            records -> {
              Attendance first = records.get(0);
              long present = records.stream().filter(Attendance::isPresent).count();
              Map<String, Object> item = new LinkedHashMap<>();
              item.put("student_id", first.getStudent().getId());
              item.put(
                  "student_name",
                  first.getStudent().getFirstName() + " " + first.getStudent().getLastName());
              item.put("roll_number", first.getStudent().getRollNumber());
              item.put("total_days", records.size());
              item.put("present_days", present);
              item.put("absent_days", records.size() - present);
              item.put(
                  "attendance_percentage",
                  records.isEmpty() ? 0.0 : present * 100.0 / records.size());
              return item;
            })
        .toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("class_name", className);
    data.put("start_date", start);
    data.put("end_date", end);
    data.put("students", students);
    return singleResponse("Class attendance report retrieved successfully", data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> attendanceForStudent(Integer studentId) {
    assertStudentOwnData(studentId);
    List<AttendanceResponseDto> records = attendanceRepository
        .findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
            currentUserService.organizationId(), studentId, currentUserService.academicYearId())
        .stream()
        .map(this::attendanceMap)
        .toList();
    return toAttendanceListResponse(records);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> attendanceReportForStudent(Integer studentId) {
    assertStudentOwnData(studentId);
    Integer organizationId = currentUserService.organizationId();
    List<Attendance> rows = attendanceRepository
        .findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
            organizationId, studentId, currentUserService.academicYearId());
    long present = rows.stream().filter(Attendance::isPresent).count();
    List<AttendanceResponseDto> records = rows.stream()
        .map(row -> {
          AttendanceResponseDto record = attendanceMap(row);
          return new AttendanceResponseDto(
              record.id(), record.studentId(), record.studentName(), record.organizationId(),
              record.attendanceDate(), record.standardId(), record.academicYearId(), record.present(),
              record.reason(), record.markedBy(), record.subjectId(), record.slot(),
              row.getMarkedBy(), row.getCreatedAt());
        })
        .toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("student_id", studentId);
    data.put("total_days", rows.size());
    data.put("present_days", present);
    data.put("absent_days", rows.size() - present);
    data.put("attendance_percentage", rows.isEmpty() ? 0.0 : present * 100.0 / rows.size());
    data.put("records", records);
    return singleResponse("Student attendance report retrieved successfully", data);
  }

  private List<Integer> classStandardIds(String className, Integer organizationId, Integer yearId) {
    List<Integer> ids = standardRepository
        .findAllByOrganization_IdAndAcademicYear_IdAndClassNameIgnoreCase(
            organizationId, yearId, className)
        .stream()
        .map(s -> s.getId())
        .toList();
    return ids;
  }

  private Attendance attendance(Integer attendanceId) {
    return attendanceRepository
        .findByIdAndOrganization_Id(attendanceId, currentUserService.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance was not found"));
  }

  private void assertStudentOwnData(Integer studentId) {
    Integer organizationId = currentUserService.organizationId();
    String role = currentUserService.role();
    if (!"STUDENT".equalsIgnoreCase(role) && !"PARENT".equalsIgnoreCase(role)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only students and parents can use this endpoint");
    }
    var student = studentRepository
        .findByIdAndOrganization_Id(studentId, organizationId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    var user = currentUserService.requireUser(currentUserService.userId());
    boolean allowed = "STUDENT".equalsIgnoreCase(role)
        ? sameContact(user.getEmail(), student.getEmail())
        : sameContact(user.getEmail(), student.getParentEmail())
            || sameContact(user.getEmail(), student.getFatherEmail())
            || sameContact(user.getEmail(), student.getMotherEmail())
            || com.ellifo.backend.util.FamilyUtils.samePhone(user.getPhone(), student.getParentPhone())
            || com.ellifo.backend.util.FamilyUtils.samePhone(user.getPhone(), student.getFatherPhone())
            || com.ellifo.backend.util.FamilyUtils.samePhone(user.getPhone(), student.getMotherPhone());
    if (!allowed) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "You can only view attendance for your own student account");
    }
  }

  @RequiresPermission(value = "ADD_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> bulkMarkSubject(AttendanceBulkMarkDto request) {
    requireAttendanceScope("ADD", request.standardId());
    Integer organizationId = currentUserService.organizationId();
    Integer standardId = request.standardId();
    Integer subjectId = request.subjectId();
    LocalDate attendanceDate = request.attendanceDate();
    if (standardId == null
        || subjectId == null
        || attendanceDate == null
        || request.attendanceRecords() == null
        || request.attendanceRecords().isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "standard_id, subject_id, attendanceDate, and attendanceRecords are required");
    }
    var standard = standardService.reference(standardId);
    var subject = subjectService.reference(subjectId);
    Integer yearId = requireCurrentAcademicYearId();
    Map<Integer, Student> enrolledStudents = enrolledStudents(standardId, organizationId, yearId);
    int slot = request.slot() == null ? 1 : request.slot();
    if (slot < 1) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "slot must be greater than zero");
    }
    Map<Integer, SubjectAttendance> existing = existingSubjectAttendance(
        organizationId, standardId, subjectId, yearId, attendanceDate, slot);
    Organization organization = entityManager.getReference(Organization.class, organizationId);
    AcademicYear academicYear = entityManager.getReference(AcademicYear.class, yearId);

    List<SubjectAttendance> toSave = prepareSubjectAttendanceRecords(
        request, enrolledStudents, existing, organization, standard, subject, academicYear,
        attendanceDate, slot);
    List<SubjectAttendance> saved = subjectAttendanceRepository.saveAll(toSave);
    return subjectAttendanceBulkMarkResponse(standardId, subjectId, attendanceDate, slot, saved);
  }

  /**
   * Loads a class subject's existing slot rows once before preparing the bulk
   * update.
   */
  private Map<Integer, SubjectAttendance> existingSubjectAttendance(
      Integer organizationId,
      Integer standardId,
      Integer subjectId,
      Integer yearId,
      LocalDate attendanceDate,
      int slot) {
    Map<Integer, SubjectAttendance> existing = new HashMap<>();
    for (SubjectAttendance attendance : subjectAttendanceRepository
        .findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateAndSlot(
            organizationId, standardId, subjectId, yearId, attendanceDate, slot)) {
      existing.put(attendance.getStudent().getId(), attendance);
    }
    return existing;
  }

  /**
   * Prepares subject attendance rows after checking duplicate IDs and current
   * class enrollment.
   */
  private List<SubjectAttendance> prepareSubjectAttendanceRecords(
      AttendanceBulkMarkDto request,
      Map<Integer, Student> enrolledStudents,
      Map<Integer, SubjectAttendance> existing,
      Organization organization,
      Standard standard,
      Subject subject,
      AcademicYear academicYear,
      LocalDate attendanceDate,
      int slot) {
    Set<Integer> submitted = new java.util.HashSet<>();
    List<SubjectAttendance> attendanceRecords = new ArrayList<>();
    Integer userId = currentUserService.userId();
    for (AttendanceBulkMarkDto.AttendanceMarkItemDto item : request.attendanceRecords()) {
      if (!submitted.add(item.studentId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Duplicate student_id in attendanceRecords: " + item.studentId());
      }
      Student student = enrolledStudents.get(item.studentId());
      if (student == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Student " + item.studentId() + " is not enrolled in this class for the current academic year");
      }
      SubjectAttendance attendance = existing.getOrDefault(item.studentId(), new SubjectAttendance());
      attendance.setStudent(student);
      attendance.setOrganization(organization);
      attendance.setStandard(standard);
      attendance.setSubject(subject);
      attendance.setAcademicYear(academicYear);
      attendance.setAttendanceDate(attendanceDate);
      attendance.setSlot(slot);
      attendance.setPresent(item.present());
      attendance.setReason(item.reason() == null || item.reason().isBlank() ? null : item.reason().trim());
      attendance.setMarkedBy(String.valueOf(userId));
      if (attendance.getCreatedAt() == null)
        attendance.setCreatedAt(java.time.Instant.now());
      attendance.setUpdatedAt(java.time.Instant.now());
      attendanceRecords.add(attendance);
    }
    return attendanceRecords;
  }

  /**
   * Returns the subject attendance API payload for rows written by the batch
   * operation.
   */
  private ApiResponseDto<?> subjectAttendanceBulkMarkResponse(
      Integer standardId,
      Integer subjectId,
      LocalDate attendanceDate,
      int slot,
      List<SubjectAttendance> saved) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("standard_id", standardId);
    data.put("subject_id", subjectId);
    data.put("attendance_date", attendanceDate);
    data.put("slot", slot);
    data.put("saved_count", saved.size());
    data.put("attendance_records", saved.stream().map(this::subjectAttendanceMap).toList());
    return ApiResponseDto.success("Subject attendance marked successfully", data)
        .withExtra("count", saved.size());
  }

  @RequiresPermission(value = "DELETE_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> deleteSubjectAttendanceByClassSubjectDate(
      SubjectAttendanceDeleteFilterDto filter) {
    requireAttendanceScope("DELETE", filter.standardId());
    Integer organizationId = currentUserService.organizationId();
    if (filter.standardId() == null || filter.subjectId() == null || filter.date() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "standard_id, subject_id, and date are required");
    }
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A current academic year must be configured");
    }
    if (filter.slot() != null && filter.slot() < 1) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "slot must be greater than zero");
    }
    long deleted = filter.slot() == null
        ? subjectAttendanceRepository
            .deleteAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDate(
                organizationId, filter.standardId(), filter.subjectId(), yearId, filter.date())
        : subjectAttendanceRepository
            .deleteAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateAndSlot(
                organizationId, filter.standardId(), filter.subjectId(), yearId, filter.date(), filter.slot());
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("deleted_count", deleted);
    data.put("standard_id", filter.standardId());
    data.put("subject_id", filter.subjectId());
    data.put("date", filter.date());
    if (filter.slot() != null) data.put("slot", filter.slot());
    return singleResponse("Subject attendance deleted successfully", data);
  }

  @RequiresPermission(value = "EDIT_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> updateSubjectAttendance(
      Integer attendanceId, SubjectAttendanceUpdateRequestDto request) {
    SubjectAttendance attendance = subjectAttendance(attendanceId);
    requireAttendanceScope("EDIT", attendance.getStandard().getId());
    attendance.setPresent(request.present());
    attendance.setReason(request.reason());
    attendance.setMarkedBy(String.valueOf(currentUserService.userId()));
    attendance.setUpdatedAt(java.time.Instant.now());
    SubjectAttendance saved = subjectAttendanceRepository.save(attendance);
    return singleResponse("Subject attendance updated successfully", subjectAttendanceMap(saved));
  }

  @RequiresPermission(value = "DELETE_ATTENDANCE", allowScoped = true)
  @Transactional
  public ApiResponseDto<?> deleteSubjectAttendance(Integer attendanceId) {
    SubjectAttendance attendance = subjectAttendance(attendanceId);
    requireAttendanceScope("DELETE", attendance.getStandard().getId());

    subjectAttendanceRepository.delete(attendance);
    return singleResponse("Subject attendance deleted successfully", Map.of("id", attendanceId));
  }

  @RequiresPermission(value = "VIEW_ATTENDANCE", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<?> getSubjectAttendance(Integer attendanceId) {
    SubjectAttendance attendance = subjectAttendance(attendanceId);
    requireAttendanceScope("VIEW", attendance.getStandard().getId());

    return singleResponse(
        "Subject attendance retrieved successfully", subjectAttendanceMap(attendance));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> subjectAttendanceForStudent(Integer studentId) {
    assertStudentOwnData(studentId);
    Integer organizationId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    List<AttendanceResponseDto> data = yearId == null ? List.of() : subjectAttendanceRepository
        .findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
            organizationId, studentId, yearId)
        .stream()
        .map(this::subjectAttendanceMap)
        .toList();
    return toAttendanceListResponse(data);
  }

  private boolean sameContact(String first, String second) {
    return first != null && second != null && first.trim().equalsIgnoreCase(second.trim());
  }

  private SubjectAttendance subjectAttendance(Integer attendanceId) {
    return subjectAttendanceRepository
        .findByIdAndOrganization_Id(attendanceId, currentUserService.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Subject attendance was not found"));
  }

  private <T> ApiResponseDto<T> singleResponse(String message, T data) {
    return ApiResponseDto.success(message, data);
  }

  private Integer academicYearId(Integer value, Integer organizationId) {
    Integer yearId = value;
    if (yearId == null)
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A current academic year must be configured");
    return yearId;
  }

  private AttendanceResponseDto attendanceMap(Attendance row) {
    return new AttendanceResponseDto(
        row.getId(), row.getStudent().getId(),
        row.getStudent().getFirstName() + " " + row.getStudent().getLastName(),
        row.getOrganization().getId(), row.getAttendanceDate(), row.getStandard().getId(),
        row.getAcademicYear() == null ? null : row.getAcademicYear().getId(), row.isPresent(),
        row.getReason(), row.getMarkedBy(), null, null, null, null);
  }

  private AttendanceResponseDto subjectAttendanceMap(SubjectAttendance row) {
    return new AttendanceResponseDto(
        row.getId(),
        row.getStudent().getId(),
        row.getStudent().getFirstName() + " " + row.getStudent().getLastName(),
        row.getOrganization().getId(),
        row.getAttendanceDate(),
        row.getStandard().getId(),
        row.getAcademicYear() == null ? null : row.getAcademicYear().getId(),
        row.isPresent(),
        row.getReason(),
        row.getMarkedBy(),
        row.getSubject().getId(), row.getSlot(), null, null);
  }

  private ApiResponseDto<List<AttendanceResponseDto>> toAttendanceListResponse(
      List<AttendanceResponseDto> data) {
    return ApiResponseDto.success("Attendance retrieved successfully", data)
        .withExtra("count", data.size());
  }

}
