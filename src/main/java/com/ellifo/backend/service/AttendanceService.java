package com.ellifo.backend.service;

import com.ellifo.backend.dto.AttendanceRangeFilterDto;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AttendanceBulkMarkDto;
import com.ellifo.backend.dto.MonthlyAttendanceMatrixFilterDto;
import com.ellifo.backend.dto.SubjectAttendanceDeleteFilterDto;
import com.ellifo.backend.dto.AttendanceDeleteFilterDto;
import com.ellifo.backend.entity.Attendance;
import com.ellifo.backend.entity.SubjectAttendance;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.SubjectAttendanceRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.RequiresPermission;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AttendanceService {
    private final AttendanceRepository attendanceRepository;
    private final SubjectAttendanceRepository subjectAttendanceRepository;
    private final StudentStandardRepository studentStandardRepository;
    private final StudentRepository studentRepository;
    private final StandardRepository standardRepository;
    private final TeacherStandardSubjectRepository assignmentRepository;
    private final CurrentUserService currentUserService;
    private final OrganizationService organizationService;
    private final AcademicYearService academicYearService;
    private final StandardService standardService;
    private final SubjectService subjectService;
    private final UserService userService;

    public AttendanceService(AttendanceRepository attendanceRepository,
            SubjectAttendanceRepository subjectAttendanceRepository,
            StudentStandardRepository studentStandardRepository,
            StudentRepository studentRepository,
            StandardRepository standardRepository,
            TeacherStandardSubjectRepository assignmentRepository,
            CurrentUserService currentUserService,
            OrganizationService organizationService,
            AcademicYearService academicYearService,
            StandardService standardService,
            SubjectService subjectService,
            UserService userService) {
        this.attendanceRepository = attendanceRepository;
        this.subjectAttendanceRepository = subjectAttendanceRepository;
        this.studentStandardRepository = studentStandardRepository;
        this.studentRepository = studentRepository;
        this.standardRepository = standardRepository;
        this.assignmentRepository = assignmentRepository;
        this.currentUserService = currentUserService;
        this.organizationService = organizationService;
        this.academicYearService = academicYearService;
        this.standardService = standardService;
        this.subjectService = subjectService;
        this.userService = userService;
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> monthlyMatrix(MonthlyAttendanceMatrixFilterDto filter) {
        Integer organizationId = currentUserService.organizationId();
        Integer standardId = filter.standardId();
        if (standardId == null || filter.month() == null || filter.year() == null
                || filter.month() < 1 || filter.month() > 12 || filter.year() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "standard_id, month (1-12), and year are required");
        }
        standardService.requireInOrganization(standardId, organizationId);
        Set<Integer> allowedStandards = teacherStandardIds(false, null, organizationId);
        if (allowedStandards != null && !allowedStandards.contains(standardId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this class");
        }
        Integer yearId = organizationService.currentAcademicYearId(organizationId);
        if (yearId == null || academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A current academic year must be configured");
        }

        YearMonth month = YearMonth.of(filter.year(), filter.month());
        LocalDate first = month.atDay(1);
        LocalDate last = month.atEndOfMonth();
        Map<String, Object> data = new LinkedHashMap<>();
        List<LocalDate> workingDates = first.datesUntil(last.plusDays(1))
                .filter(date -> date.getDayOfWeek() != DayOfWeek.SATURDAY
                        && date.getDayOfWeek() != DayOfWeek.SUNDAY)
                .toList();
        List<Attendance> records = attendanceRepository
                .findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetween(
                        organizationId, standardId, yearId, first, last);
        Map<Integer, Map<Integer, String>> markedDays = new LinkedHashMap<>();
        for (Attendance record : records) {
            markedDays.computeIfAbsent(record.getStudent().getId(), ignored -> new LinkedHashMap<>())
                    .put(record.getAttendanceDate().getDayOfMonth(), record.isPresent() ? "P" : "A");
        }

        List<Map<String, Object>> students = new ArrayList<>();
        List<Double> percentages = new ArrayList<>();
        int totalPresent = 0;
        int totalAbsent = 0;
        int defaulters = 0;
        int exemplary = 0;
        for (var enrollment : studentStandardRepository
                .findAllByStandard_IdAndOrganization_IdAndAcademicYear_IdOrderByStudent_RollNumberAsc(
                        standardId, organizationId, yearId)) {
            var student = enrollment.getStudent();
            Map<Integer, String> marks = markedDays.getOrDefault(student.getId(), Map.of());
            int present = (int) marks.values().stream().filter("P"::equals).count();
            int absent = (int) marks.values().stream().filter("A"::equals).count();
            int recorded = present + absent;
            Double percentage = recorded == 0 ? null : present * 100.0 / recorded;
            if (percentage != null)
                percentages.add(percentage);
            boolean defaulter = percentage != null && percentage < 75.0;
            boolean isExemplary = percentage != null && percentage >= 100.0;
            if (defaulter)
                defaulters++;
            if (isExemplary)
                exemplary++;
            totalPresent += present;
            totalAbsent += absent;

            Map<String, Object> days = new LinkedHashMap<>();
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                days.put(String.valueOf(day), date.getDayOfWeek() == DayOfWeek.SATURDAY
                        || date.getDayOfWeek() == DayOfWeek.SUNDAY ? "H" : marks.get(day));
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("student_id", student.getId());
            item.put("name", (student.getFirstName() + " " + student.getLastName()).trim());
            item.put("roll_number", student.getRollNumber());
            item.put("days", days);
            item.put("present_count", present);
            item.put("absent_count", absent);
            item.put("working_days", recorded);
            item.put("percentage", percentage);
            item.put("is_defaulter", defaulter);
            item.put("is_exemplary", isExemplary);
            students.add(item);
        }
        double average = percentages.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        Map<String, Object> matrix = new LinkedHashMap<>();
        matrix.put("standard_id", standardId);
        matrix.put("academic_year_id", yearId);
        matrix.put("month", filter.month());
        matrix.put("year", filter.year());
        matrix.put("days_in_month", month.lengthOfMonth());
        matrix.put("working_days", workingDates.size());
        matrix.put("calendar_working_days", workingDates.size());
        matrix.put("class_average", percentages.isEmpty() ? null : average);
        matrix.put("total_present_days", totalPresent);
        matrix.put("total_absent_days", totalAbsent);
        matrix.put("defaulter_count", defaulters);
        matrix.put("exemplary_count", exemplary);
        matrix.put("holidays", List.of());
        matrix.put("students", students);
        return ApiResponseDto.success("Monthly attendance matrix retrieved successfully", matrix)
                .withExtra("count", students.size());
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> classAttendance(AttendanceRangeFilterDto filter) {
        Integer organizationId = currentUserService.organizationId();
        Integer yearId = academicYearId(filter.academicYearId(), organizationId);
        LocalDate[] range = dateRange(filter);
        Integer requestedStandardId = integer(filter.standardId());
        Set<Integer> allowedStandards = teacherStandardIds(false, null, organizationId);
        if (requestedStandardId != null) {
            standardService.requireInOrganization(requestedStandardId, organizationId);
            if (allowedStandards != null && !allowedStandards.contains(requestedStandardId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "You are not assigned to this class");
            }
            return response(attendanceRepository
                    .findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                            organizationId, requestedStandardId, yearId, range[0], range[1])
                    .stream().map(this::attendanceMap).toList());
        }
        if (allowedStandards != null && allowedStandards.isEmpty())
            return response(List.of());
        if (allowedStandards != null) {
            return response(attendanceRepository
                    .findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                            organizationId, allowedStandards, yearId, range[0], range[1])
                    .stream().map(this::attendanceMap).toList());
        }
        List<Attendance> attendances = attendanceRepository
                .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        organizationId, yearId, range[0], range[1]);
        return response(attendances.stream().map(this::attendanceMap).toList());
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> subjectAttendance(AttendanceRangeFilterDto filter) {
        Integer organizationId = currentUserService.organizationId();
        Integer yearId = academicYearId(filter.academicYearId(), organizationId);
        LocalDate[] range = dateRange(filter);
        Integer standardId = integer(filter.standardId());
        Integer subjectId = integer(filter.subjectId());
        if (standardId == null || subjectId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "standard_id and subject_id are required");
        }
        standardService.requireInOrganization(standardId, organizationId);
        var subject = subjectService.requireInOrganization(subjectId, organizationId);
        if (subject.getStandard() == null || !standardId.equals(subject.getStandard().getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject was not found in this class");
        }
        Set<Integer> allowedStandards = teacherStandardIds(true, subjectId, organizationId);
        if (allowedStandards != null && !allowedStandards.contains(standardId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not assigned to this class subject");
        }
        Integer slot = integer(filter.slot());
        List<SubjectAttendance> attendances = subjectAttendanceRepository
                .findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        organizationId, standardId, subjectId, yearId, range[0], range[1]);
        if (slot != null)
            attendances = attendances.stream()
                    .filter(row -> slot.equals(row.getSlot())).toList();
        return response(attendances.stream().map(this::subjectAttendanceMap).toList());
    }

    @RequiresPermission("ADD_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> bulkMark(AttendanceBulkMarkDto request) {
        Integer organizationId = currentUserService.organizationId();
        Integer standardId = request.standardId();
        LocalDate attendanceDate = request.attendanceDate();
        if (standardId == null || attendanceDate == null || request.attendanceRecords() == null
                || request.attendanceRecords().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "standard_id, attendanceDate, and attendanceRecords are required");
        }
        var standard = standardService.requireInOrganization(standardId, organizationId);
        Integer yearId = standard.getAcademicYear() == null
                ? organizationService.currentAcademicYearId(organizationId)
                : standard.getAcademicYear().getId();
        if (yearId == null || academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A current academic year must be configured");
        }
        Set<Integer> allowedStandards = teacherStandardIds(false, null, organizationId);
        if (allowedStandards != null && !allowedStandards.contains(standardId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this class");
        }

        var enrollments = studentStandardRepository
                .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(standardId, organizationId, yearId);
        Map<Integer, com.ellifo.backend.entity.Student> enrolledStudents = new HashMap<>();
        for (var enrollment : enrollments)
            enrolledStudents.put(enrollment.getStudent().getId(), enrollment.getStudent());
        Map<Integer, Attendance> existing = new HashMap<>();
        for (Attendance row : attendanceRepository
                .findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetween(
                        organizationId, standardId, yearId, attendanceDate, attendanceDate)) {
            existing.put(row.getStudent().getId(), row);
        }
        var organization = organizationService.findActive(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
        var academicYear = academicYearService.findInOrganization(yearId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found"));

        Set<Integer> submitted = new java.util.HashSet<>();
        List<Attendance> toSave = new ArrayList<>();
        Integer userId = currentUserService.userId();
        for (AttendanceBulkMarkDto.AttendanceMarkItemDto item : request.attendanceRecords()) {
            if (item.studentId() == null || item.present() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Each attendance record requires student_id and is_present");
            }
            if (!submitted.add(item.studentId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Duplicate student_id in attendanceRecords: " + item.studentId());
            }
            var student = enrolledStudents.get(item.studentId());
            if (student == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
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
            toSave.add(attendance);
        }
        List<Attendance> saved = attendanceRepository.saveAll(toSave);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("standard_id", standardId);
        data.put("attendance_date", attendanceDate);
        data.put("saved_count", saved.size());
        data.put("attendance_records", saved.stream().map(this::attendanceMap).toList());
        return ApiResponseDto.success("Attendance marked successfully", data)
                .withExtra("count", saved.size());
    }

    @RequiresPermission("DELETE_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> deleteAttendanceByClassDate(AttendanceDeleteFilterDto filter) {
        Integer organizationId = currentUserService.organizationId();
        if (filter.standardId() == null || filter.date() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "standard_id and date are required");
        }
        standardService.requireInOrganization(filter.standardId(), organizationId);
        Set<Integer> allowed = teacherStandardIds(false, null, organizationId);
        if (allowed != null && !allowed.contains(filter.standardId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this class");
        }
        Integer yearId = academicYearId(null, organizationId);
        long deleted = attendanceRepository.deleteAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDate(
                organizationId, filter.standardId(), yearId, filter.date());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("standard_id", filter.standardId());
        data.put("date", filter.date());
        data.put("deleted_count", deleted);
        return singleResponse("Attendance deleted successfully", data);
    }

    @RequiresPermission("EDIT_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> updateAttendance(Integer attendanceId, Map<String, Object> request) {
        Attendance attendance = attendance(attendanceId);
        ensureAttendanceAccess(attendance);
        if (!(request.get("is_present") instanceof Boolean present)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "is_present must be a boolean");
        }
        attendance.setPresent(present);
        Object reason = request.get("reason");
        attendance.setReason(reason == null || reason.toString().isBlank() ? null : reason.toString().trim());
        attendance.setMarkedBy(String.valueOf(currentUserService.userId()));
        attendance.setUpdatedAt(java.time.Instant.now());
        return singleResponse("Attendance updated successfully",
                attendanceMap(attendanceRepository.save(attendance)));
    }

    @RequiresPermission("DELETE_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> deleteAttendance(Integer attendanceId) {
        Attendance attendance = attendance(attendanceId);
        ensureAttendanceAccess(attendance);
        attendanceRepository.delete(attendance);
        return singleResponse("Attendance deleted successfully", Map.of("id", attendanceId));
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getAttendance(Integer attendanceId) {
        Attendance attendance = attendance(attendanceId);
        ensureAttendanceAccess(attendance);
        return singleResponse("Attendance retrieved successfully", attendanceMap(attendance));
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> dailySummary(LocalDate date) {
        Integer organizationId = currentUserService.organizationId();
        LocalDate targetDate = date == null ? LocalDate.now() : date;
        Integer yearId = academicYearId(null, organizationId);
        List<Attendance> rows = attendanceRepository
                .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDate(organizationId, yearId, targetDate);
        Set<Integer> allowed = teacherStandardIds(false, null, organizationId);
        if (allowed != null)
            rows = rows.stream().filter(row -> allowed.contains(row.getStandard().getId())).toList();
        long present = rows.stream().filter(Attendance::isPresent).count();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("date", targetDate);
        data.put("total_students", rows.size());
        data.put("present_count", present);
        data.put("absent_count", rows.size() - present);
        data.put("attendance_percentage", rows.isEmpty() ? 0.0 : present * 100.0 / rows.size());
        return singleResponse("Daily attendance summary retrieved successfully", data);
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> attendanceByClassName(String className, LocalDate date) {
        Integer organizationId = currentUserService.organizationId();
        Integer yearId = academicYearId(null, organizationId);
        List<Integer> standardIds = classStandardIds(className, organizationId, yearId);
        LocalDate targetDate = date == null ? LocalDate.now() : date;
        List<Attendance> rows = standardIds.isEmpty() ? List.of()
                : attendanceRepository
                        .findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                                organizationId, standardIds, yearId, targetDate, targetDate);
        return response(rows.stream().map(this::attendanceMap).toList());
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> classAttendanceReport(String className, String startDate, String endDate) {
        Integer organizationId = currentUserService.organizationId();
        Integer yearId = academicYearId(null, organizationId);
        List<Integer> standardIds = classStandardIds(className, organizationId, yearId);
        LocalDate start = startDate == null || startDate.isBlank()
                ? LocalDate.of(LocalDate.now().getYear(), 1, 1)
                : date(startDate);
        LocalDate end = endDate == null || endDate.isBlank() ? LocalDate.now() : date(endDate);
        if (start.isAfter(end))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "start_date cannot be after end_date");
        List<Attendance> rows = standardIds.isEmpty() ? List.of()
                : attendanceRepository
                        .findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                                organizationId, standardIds, yearId, start, end);
        List<Map<String, Object>> students = rows.stream().collect(Collectors.groupingBy(
                row -> row.getStudent().getId(), LinkedHashMap::new, Collectors.toList()))
                .values().stream().map(records -> {
                    Attendance first = records.get(0);
                    long present = records.stream().filter(Attendance::isPresent).count();
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("student_id", first.getStudent().getId());
                    item.put("student_name",
                            first.getStudent().getFirstName() + " " + first.getStudent().getLastName());
                    item.put("roll_number", first.getStudent().getRollNumber());
                    item.put("total_days", records.size());
                    item.put("present_days", present);
                    item.put("absent_days", records.size() - present);
                    item.put("attendance_percentage", records.isEmpty() ? 0.0 : present * 100.0 / records.size());
                    return item;
                }).toList();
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
        Integer organizationId = currentUserService.organizationId();
        Integer yearId = academicYearId(null, organizationId);
        List<Map<String, Object>> records = attendanceRepository
                .findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
                        organizationId, studentId, yearId)
                .stream().map(this::attendanceMap).toList();
        return response(records);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> attendanceReportForStudent(Integer studentId) {
        assertStudentOwnData(studentId);
        Integer organizationId = currentUserService.organizationId();
        Integer yearId = academicYearId(null, organizationId);
        List<Attendance> rows = attendanceRepository
                .findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
                        organizationId, studentId, yearId);
        long present = rows.stream().filter(Attendance::isPresent).count();
        List<Map<String, Object>> records = rows.stream().map(row -> {
            Map<String, Object> record = attendanceMap(row);
            record.put("marked_by_name", row.getMarkedBy());
            record.put("created_at", row.getCreatedAt());
            return record;
        }).toList();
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
        if (className == null || className.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "className is required");
        }
        List<Integer> ids = standardRepository
                .findAllByOrganization_IdAndAcademicYear_IdAndClassNameIgnoreCase(
                        organizationId, yearId, className.trim())
                .stream().map(s -> s.getId()).toList();
        Set<Integer> allowed = teacherStandardIds(false, null, organizationId);
        return allowed == null ? ids : ids.stream().filter(allowed::contains).toList();
    }

    private Attendance attendance(Integer attendanceId) {
        return attendanceRepository.findByIdAndOrganization_Id(attendanceId, currentUserService.organizationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance was not found"));
    }

    private void ensureAttendanceAccess(Attendance attendance) {
        Set<Integer> allowed = teacherStandardIds(false, null, attendance.getOrganization().getId());
        if (allowed != null && !allowed.contains(attendance.getStandard().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this class");
        }
    }

    private void assertStudentOwnData(Integer studentId) {
        Integer organizationId = currentUserService.organizationId();
        var user = userService.requireInOrganization(currentUserService.userId(), organizationId);
        if (!"STUDENT".equalsIgnoreCase(user.getRole()) && !"PARENT".equalsIgnoreCase(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only students and parents can use this endpoint");
        }
        var student = studentRepository.findByIdAndOrganization_Id(studentId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        String email = user.getEmail();
        if (email == null || (!email.equalsIgnoreCase(student.getEmail())
                && !email.equalsIgnoreCase(student.getParentEmail()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only view attendance for your own student account");
        }
    }

    @RequiresPermission("ADD_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> bulkMarkSubject(AttendanceBulkMarkDto request) {
        Integer organizationId = currentUserService.organizationId();
        Integer standardId = request.standardId();
        Integer subjectId = request.subjectId();
        LocalDate attendanceDate = request.attendanceDate();
        if (standardId == null || subjectId == null || attendanceDate == null
                || request.attendanceRecords() == null || request.attendanceRecords().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "standard_id, subject_id, attendanceDate, and attendanceRecords are required");
        }
        var standard = standardService.requireInOrganization(standardId, organizationId);
        var subject = subjectService.requireInOrganization(subjectId, organizationId);
        if (subject.getStandard() == null || !standardId.equals(subject.getStandard().getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject was not found in this class");
        }
        Integer yearId = standard.getAcademicYear() == null
                ? organizationService.currentAcademicYearId(organizationId)
                : standard.getAcademicYear().getId();
        if (yearId == null || academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A current academic year must be configured");
        }
        Set<Integer> allowedStandards = teacherStandardIds(true, subjectId, organizationId);
        if (allowedStandards != null && !allowedStandards.contains(standardId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not assigned to this class subject");
        }

        var enrollments = studentStandardRepository
                .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(standardId, organizationId, yearId);
        Map<Integer, com.ellifo.backend.entity.Student> enrolledStudents = new HashMap<>();
        for (var enrollment : enrollments)
            enrolledStudents.put(enrollment.getStudent().getId(), enrollment.getStudent());
        int slot = 1;
        Map<Integer, SubjectAttendance> existing = new HashMap<>();
        for (SubjectAttendance row : subjectAttendanceRepository
                .findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateAndSlot(
                        organizationId, standardId, subjectId, yearId, attendanceDate, slot)) {
            existing.put(row.getStudent().getId(), row);
        }
        var organization = organizationService.findActive(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
        var academicYear = academicYearService.findInOrganization(yearId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found"));

        Set<Integer> submitted = new java.util.HashSet<>();
        List<SubjectAttendance> toSave = new ArrayList<>();
        Integer userId = currentUserService.userId();
        for (AttendanceBulkMarkDto.AttendanceMarkItemDto item : request.attendanceRecords()) {
            if (item.studentId() == null || item.present() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Each attendance record requires student_id and is_present");
            }
            if (!submitted.add(item.studentId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Duplicate student_id in attendanceRecords: " + item.studentId());
            }
            var student = enrolledStudents.get(item.studentId());
            if (student == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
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
            toSave.add(attendance);
        }
        List<SubjectAttendance> saved = subjectAttendanceRepository.saveAll(toSave);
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

    @RequiresPermission("DELETE_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> deleteSubjectAttendanceByClassSubjectDate(
            SubjectAttendanceDeleteFilterDto filter) {
        Integer organizationId = currentUserService.organizationId();
        if (filter.standardId() == null || filter.subjectId() == null || filter.date() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "standard_id, subject_id, and date are required");
        }
        standardService.requireInOrganization(filter.standardId(), organizationId);
        var subject = subjectService.requireInOrganization(filter.subjectId(), organizationId);
        if (subject.getStandard() == null || !filter.standardId().equals(subject.getStandard().getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject was not found in this class");
        }
        Integer yearId = organizationService.currentAcademicYearId(organizationId);
        if (yearId == null || academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A current academic year must be configured");
        }
        Set<Integer> allowedStandards = teacherStandardIds(true, filter.subjectId(), organizationId);
        if (allowedStandards != null && !allowedStandards.contains(filter.standardId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not assigned to this class subject");
        }
        long deleted = subjectAttendanceRepository
                .deleteAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDate(
                        organizationId, filter.standardId(), filter.subjectId(), yearId, filter.date());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deleted_count", deleted);
        data.put("standard_id", filter.standardId());
        data.put("subject_id", filter.subjectId());
        data.put("date", filter.date());
        return singleResponse("Subject attendance deleted successfully", data);
    }

    @RequiresPermission("EDIT_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> updateSubjectAttendance(Integer attendanceId, Map<String, Object> request) {
        SubjectAttendance attendance = subjectAttendance(attendanceId);
        ensureSubjectAttendanceAccess(attendance);
        Object presentValue = request.get("is_present");
        if (!(presentValue instanceof Boolean present)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "is_present must be a boolean");
        }
        attendance.setPresent(present);
        Object reason = request.get("reason");
        attendance.setReason(reason == null || reason.toString().isBlank() ? null : reason.toString().trim());
        attendance.setMarkedBy(String.valueOf(currentUserService.userId()));
        attendance.setUpdatedAt(java.time.Instant.now());
        SubjectAttendance saved = subjectAttendanceRepository.save(attendance);
        return singleResponse("Subject attendance updated successfully", subjectAttendanceMap(saved));
    }

    @RequiresPermission("DELETE_ATTENDANCE")
    @Transactional
    public ApiResponseDto<?> deleteSubjectAttendance(Integer attendanceId) {
        SubjectAttendance attendance = subjectAttendance(attendanceId);
        ensureSubjectAttendanceAccess(attendance);
        subjectAttendanceRepository.delete(attendance);
        return singleResponse("Subject attendance deleted successfully", Map.of("id", attendanceId));
    }

    @RequiresPermission("VIEW_ATTENDANCE")
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getSubjectAttendance(Integer attendanceId) {
        SubjectAttendance attendance = subjectAttendance(attendanceId);
        ensureSubjectAttendanceAccess(attendance);
        return singleResponse("Subject attendance retrieved successfully", subjectAttendanceMap(attendance));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> subjectAttendanceForStudent(Integer studentId) {
        Integer organizationId = currentUserService.organizationId();
        var user = userService.requireInOrganization(currentUserService.userId(), organizationId);
        if (!"STUDENT".equalsIgnoreCase(user.getRole()) && !"PARENT".equalsIgnoreCase(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only students and parents can use this endpoint");
        }
        var student = studentRepository.findByIdAndOrganization_Id(studentId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        String email = user.getEmail();
        boolean ownsStudent = email != null && (email.equalsIgnoreCase(student.getEmail())
                || email.equalsIgnoreCase(student.getParentEmail()));
        if (!ownsStudent) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only view attendance for your own student account");
        }
        List<Map<String, Object>> data = subjectAttendanceRepository
                .findAllByOrganization_IdAndStudent_IdOrderByAttendanceDateDesc(organizationId, studentId)
                .stream().map(this::subjectAttendanceMap).toList();
        return response(data);
    }

    private SubjectAttendance subjectAttendance(Integer attendanceId) {
        return subjectAttendanceRepository.findByIdAndOrganization_Id(attendanceId,
                currentUserService.organizationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Subject attendance was not found"));
    }

    private void ensureSubjectAttendanceAccess(SubjectAttendance attendance) {
        Set<Integer> allowedStandards = teacherStandardIds(true, attendance.getSubject().getId(),
                attendance.getOrganization().getId());
        if (allowedStandards != null && !allowedStandards.contains(attendance.getStandard().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not assigned to this class subject");
        }
    }

    private ApiResponseDto<Map<String, Object>> singleResponse(String message, Map<String, Object> data) {
        return ApiResponseDto.success(message, data);
    }

    private Set<Integer> teacherStandardIds(boolean subjectAttendance, Integer subjectId, Integer organizationId) {
        if (!"TEACHER".equalsIgnoreCase(currentUserService.role()))
            return null;
        Integer userId = currentUserService.userId();
        return assignmentRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(assignment -> userId.equals(assignment.getUser().getId()))
                .filter(assignment -> {
                    if (subjectAttendance) {
                        return assignment.getSubject() != null
                                && subjectId.equals(assignment.getSubject().getId());
                    }
                    return "CLASS_TEACHER".equalsIgnoreCase(assignment.getType())
                            || assignment.isClassTeacher();
                })
                .map(assignment -> assignment.getStandard() == null ? null : assignment.getStandard().getId())
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private Integer academicYearId(String value, Integer organizationId) {
        Integer yearId = value == null || value.isBlank()
                ? organizationService.currentAcademicYearId(organizationId)
                : integer(value);
        if (yearId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A current academic year must be configured");
        if (academicYearService.findInOrganization(yearId, organizationId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found");
        }
        return yearId;
    }

    private LocalDate[] dateRange(AttendanceRangeFilterDto filter) {
        LocalDate start = date(filter.startDate());
        LocalDate end = date(filter.endDate());
        if (start == null || end == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "startDate and endDate are required in YYYY-MM-DD format");
        if (start.isAfter(end))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "startDate cannot be after endDate");
        return new LocalDate[] { start, end };
    }

    private Map<String, Object> attendanceMap(Attendance row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.getId());
        item.put("student_id", row.getStudent().getId());
        item.put("student_name", row.getStudent().getFirstName() + " " + row.getStudent().getLastName());
        item.put("organization_id", row.getOrganization().getId());
        item.put("attendance_date", row.getAttendanceDate());
        item.put("standard_id", row.getStandard().getId());
        item.put("academic_year_id", row.getAcademicYear() == null ? null : row.getAcademicYear().getId());
        item.put("is_present", row.isPresent());
        item.put("reason", row.getReason());
        item.put("marked_by", row.getMarkedBy());
        return item;
    }

    private Map<String, Object> subjectAttendanceMap(SubjectAttendance row) {
        Map<String, Object> item = attendanceMapBase(row.getId(), row.getStudent().getId(),
                row.getStudent().getFirstName() + " " + row.getStudent().getLastName(),
                row.getOrganization().getId(), row.getAttendanceDate(), row.getStandard().getId(),
                row.getAcademicYear() == null ? null : row.getAcademicYear().getId(), row.isPresent(),
                row.getReason(), row.getMarkedBy());
        item.put("subject_id", row.getSubject().getId());
        item.put("slot", row.getSlot());
        return item;
    }

    private Map<String, Object> attendanceMapBase(Integer id, Integer studentId, String studentName,
            Integer organizationId, LocalDate attendanceDate, Integer standardId, Integer academicYearId,
            boolean present, String reason, String markedBy) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", id);
        item.put("student_id", studentId);
        item.put("student_name", studentName);
        item.put("organization_id", organizationId);
        item.put("attendance_date", attendanceDate);
        item.put("standard_id", standardId);
        item.put("academic_year_id", academicYearId);
        item.put("is_present", present);
        item.put("reason", reason);
        item.put("marked_by", markedBy);
        return item;
    }

    private ApiResponseDto<List<Map<String, Object>>> response(List<Map<String, Object>> data) {
        return ApiResponseDto.success("Attendance retrieved successfully", data)
                .withExtra("count", data.size());
    }

    private Integer integer(String value) {
        if (value == null || value.isBlank())
            return null;
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid numeric filter");
        }
    }

    private LocalDate date(String value) {
        if (value == null || value.isBlank())
            return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date: " + value);
        }
    }
}
