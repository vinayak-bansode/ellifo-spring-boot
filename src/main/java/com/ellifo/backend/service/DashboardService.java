package com.ellifo.backend.service;

import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.FeePaymentRepository;
import com.ellifo.backend.repository.StudentFeeRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class DashboardService {
        private final StudentRepository studentRepository;
        private final UserRepository userRepository;
        private final SubjectRepository subjectRepository;
        private final TeacherStandardSubjectRepository assignmentRepository;
        private final StudentFeeRepository studentFeeRepository;
        private final FeePaymentRepository feePaymentRepository;
        private final OrganizationService organizationService;
        private final CurrentUserService currentUserService;

        @Transactional(readOnly = true)
        public Map<String, Object> getDashboard(Integer userId, String date) {
                Integer organizationId = currentOrganizationId();
                User user = userRepository.findByIdAndOrganization_Id(userId, organizationId)
                                .orElseThrow(() -> new IllegalArgumentException("Authenticated user was not found"));

                String targetDate = date == null || date.isBlank() ? LocalDate.now().toString() : date;
                String role = user.getRole();
                long studentCount = studentRepository.countByOrganization_IdAndStatus(organizationId, "ACTIVE");
                long teacherCount = userRepository.countByOrganization_IdAndRoleAndActiveTrue(organizationId,
                                "TEACHER");

                Map<String, Object> calendar = new LinkedHashMap<>();
                calendar.put("date", targetDate);
                calendar.put("is_holiday", false);
                calendar.put("all", List.of());
                calendar.put("events", List.of());
                calendar.put("holidays", List.of());
                calendar.put("announcements", List.of());
                calendar.put("others", List.of());

                Map<String, Object> response = new LinkedHashMap<>();
                response.put("role", role);
                response.put("date", targetDate);
                response.put("student_count", studentCount);
                response.put("teacher_count", teacherCount);
                response.put("todays_timetable", List.of());
                response.put("assigned_subjects", getAssignedSubjects(user, organizationId));
                response.put("subjects", getSubjects(organizationId));
                response.put("children", List.of());
                response.put("todays_calendar", calendar);
                response.put("todays_birthdays", Map.of("students", List.of(), "teachers", List.of()));
                response.put("tomorrows_birthdays", Map.of("students", List.of(), "teachers", List.of()));
                response.put("todays_exams", List.of());
                response.put("tomorrows_exams", List.of());
                response.put("fee_stats", getFeeStats(organizationId));
                return response;
        }

        private List<Map<String, Object>> getSubjects(Integer organizationId) {
                Integer academicYearId = organizationService.currentAcademicYearId(organizationId);
                if (academicYearId == null) return List.of();
                return subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(
                                organizationId, academicYearId).stream().map(subject -> {
                        Map<String, Object> data = new LinkedHashMap<>();
                        data.put("id", subject.getId());
                        data.put("organization_id", organizationId);
                        data.put("standard_id", subject.getStandard() == null ? null : subject.getStandard().getId());
                        data.put("academic_year_id",
                                        subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId());
                        data.put("name", subject.getName());
                        data.put("code", subject.getCode());
                        data.put("description", subject.getDescription());
                        data.put("is_active", subject.isActive());
                        data.put("is_elective", subject.isElective());
                        return data;
                }).toList();
        }

        private Integer currentOrganizationId() {
                return currentUserService.organizationId();
        }

        private List<Map<String, Object>> getAssignedSubjects(User currentUser, Integer organizationId) {
                boolean schoolWide = "ADMIN".equalsIgnoreCase(currentUser.getRole())
                                || "COORDINATOR".equalsIgnoreCase(currentUser.getRole())
                                || "CO_ORDINATOR".equalsIgnoreCase(currentUser.getRole());

                List<Map<String, Object>> result = new ArrayList<>();
                for (TeacherStandardSubject assignment : assignmentRepository
                                .findAllByOrganization_Id(organizationId)) {
                        if (!schoolWide && !Objects.equals(assignment.getUser().getId(), currentUser.getId())) {
                                continue;
                        }

                        Map<String, Object> data = new LinkedHashMap<>();
                        data.put("id", assignment.getId());
                        data.put("user_id", assignment.getUser().getId());
                        data.put("organization_id", organizationId);
                        data.put("type", assignment.getType());
                        data.put("academic_year_id", assignment.getAcademicYear() == null
                                        ? null
                                        : assignment.getAcademicYear().getId());
                        data.put("standard_id", assignment.getStandard() == null
                                        ? null
                                        : assignment.getStandard().getId());
                        data.put("subject_id", assignment.getSubject() == null
                                        ? null
                                        : assignment.getSubject().getId());
                        data.put("class_teacher", assignment.isClassTeacher());

                        if (assignment.getStandard() != null) {
                                Map<String, Object> standard = new LinkedHashMap<>();
                                standard.put("id", assignment.getStandard().getId());
                                standard.put("class_name", assignment.getStandard().getClassName());
                                standard.put("section", assignment.getStandard().getSection());
                                data.put("Standard", standard);
                        }

                        if (assignment.getSubject() != null) {
                                Map<String, Object> subject = new LinkedHashMap<>();
                                subject.put("id", assignment.getSubject().getId());
                                subject.put("name", assignment.getSubject().getName());
                                subject.put("code", assignment.getSubject().getCode());
                                data.put("Subject", subject);
                        }

                        if (schoolWide && assignment.getUser() != null) {
                                Map<String, Object> teacher = new LinkedHashMap<>();
                                teacher.put("id", assignment.getUser().getId());
                                teacher.put("first_name", assignment.getUser().getFirstName());
                                teacher.put("last_name", assignment.getUser().getLastName());
                                data.put("User", teacher);
                        }

                        result.add(data);
                }
                return result;
        }

        private Map<String, Object> getFeeStats(Integer organizationId) {
                List<com.ellifo.backend.entity.StudentFee> fees = studentFeeRepository
                                .findAllByOrganization_Id(organizationId);
                List<com.ellifo.backend.entity.FeePayment> payments = feePaymentRepository
                                .findAllByOrganization_Id(organizationId);
                BigDecimal billed = fees.stream().map(fee -> fee.getCustomAmount() == null
                                ? fee.getTotalAmount()
                                : fee.getCustomAmount())
                                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal collected = fees.stream().map(com.ellifo.backend.entity.StudentFee::getPaidAmount)
                                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal pending = fees.stream()
                                .filter(f -> f.getStatus() == com.ellifo.backend.entity.StudentFeeStatus.pending
                                                || f.getStatus() == com.ellifo.backend.entity.StudentFeeStatus.partial)
                                .map(com.ellifo.backend.entity.StudentFee::getBalanceAmount)
                                .filter(java.util.Objects::nonNull)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal overdue = fees.stream()
                                .filter(f -> f.getStatus() == com.ellifo.backend.entity.StudentFeeStatus.overdue)
                                .map(com.ellifo.backend.entity.StudentFee::getBalanceAmount)
                                .filter(java.util.Objects::nonNull)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                LocalDate today = LocalDate.now();
                BigDecimal todayTotal = payments.stream().filter(p -> today.equals(p.getPaymentDate()))
                                .map(com.ellifo.backend.entity.FeePayment::getAmount).filter(java.util.Objects::nonNull)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                YearMonth month = YearMonth.now();
                BigDecimal monthTotal = payments.stream()
                                .filter(p -> p.getPaymentDate() != null
                                                && YearMonth.from(p.getPaymentDate()).equals(month))
                                .map(com.ellifo.backend.entity.FeePayment::getAmount).filter(java.util.Objects::nonNull)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                Map<String, Object> overview = Map.of("total_billed", billed, "total_collected", collected,
                                "total_pending", pending, "total_overdue", overdue);
                Map<String, Object> collection = Map.of("today", Map.of("total", todayTotal),
                                "this_month", Map.of("total", monthTotal));
                return Map.of("overview", overview, "collection", collection);
        }
}
