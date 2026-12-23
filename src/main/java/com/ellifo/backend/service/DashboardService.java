package com.ellifo.backend.service;

import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.dto.DashboardResponseDto;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.repository.FeePaymentRepository;
import com.ellifo.backend.repository.StudentFeeRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DashboardService {
  private final StudentRepository studentRepository;
  private final UserRepository userRepository;
  private final SubjectRepository subjectRepository;
  private final TeacherStandardSubjectRepository assignmentRepository;
  private final StudentFeeRepository studentFeeRepository;
  private final FeePaymentRepository feePaymentRepository;
  private final CurrentUserService currentUserService;

  @Transactional(readOnly = true)
  public DashboardResponseDto getDashboard(Integer userId, String date) {
    Integer organizationId = currentOrganizationId();
    User user =
        userRepository
            .findByIdAndOrganization_Id(userId, organizationId)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user was not found"));

    String targetDate = date == null || date.isBlank() ? LocalDate.now().toString() : date;
    String role = user.getRole();
    long studentCount = studentRepository.countByOrganization_IdAndStatus(organizationId, "ACTIVE");
    long teacherCount =
        userRepository.countByOrganization_IdAndRoleAndActiveTrue(organizationId, "TEACHER");

    Map<String, Object> calendar = new LinkedHashMap<>();
    calendar.put("date", targetDate);
    calendar.put("is_holiday", false);
    calendar.put("all", List.of());
    calendar.put("events", List.of());
    calendar.put("holidays", List.of());
    calendar.put("announcements", List.of());
    calendar.put("others", List.of());

    Map<String, Object> birthdays = Map.of("students", List.of(), "teachers", List.of());
    return new DashboardResponseDto(
        role, targetDate, studentCount, teacherCount, List.of(),
        getAssignedSubjects(user, organizationId), getSubjects(organizationId), List.of(), calendar,
        birthdays, birthdays, List.of(), List.of(), getFeeStats(organizationId));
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

  private Integer currentOrganizationId() {
    return currentUserService.organizationId();
  }

  private List<Map<String, Object>> getAssignedSubjects(User currentUser, Integer organizationId) {
    boolean schoolWide =
        "ADMIN".equalsIgnoreCase(currentUser.getRole())
            || "COORDINATOR".equalsIgnoreCase(currentUser.getRole())
            || "CO_ORDINATOR".equalsIgnoreCase(currentUser.getRole());

    List<Map<String, Object>> result = new ArrayList<>();
    for (TeacherStandardSubject assignment :
        assignmentRepository.findAllByOrganization_Id(organizationId)) {
      if (!schoolWide && !Objects.equals(assignment.getUser().getId(), currentUser.getId())) {
        continue;
      }
      result.add(assignmentDashboardRow(assignment, organizationId, schoolWide));
    }
    return result;
  }

  /** Shapes one assignment and its optional class, subject, and school-wide teacher details. */
  private Map<String, Object> assignmentDashboardRow(
      TeacherStandardSubject assignment, Integer organizationId, boolean schoolWide) {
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
    if (schoolWide) addAssignmentTeacher(data, assignment.getUser());
    return data;
  }

  private void addAssignmentStandard(Map<String, Object> data, Standard standard) {
    if (standard == null) return;
    data.put("Standard", Map.of(
        "id", standard.getId(),
        "class_name", standard.getClassName(),
        "section", Objects.toString(standard.getSection(), "")));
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
    return Map.of("today", Map.of("total", todayTotal), "this_month", Map.of("total", monthTotal));
  }
}
