package com.ellifo.backend.service;

import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves the current student's/parent's accessible classes in one batch
 * query.
 */
@Service
@RequiredArgsConstructor
public class AccessibleDataService {
  private final CurrentUserService currentUserService;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final StandardRepository standards;
  private final TeacherStandardSubjectRepository assignments;

  public record StandardScope(List<Integer> standardIds, List<Integer> studentIds,
      Map<String, List<Integer>> studentStandardIds) {
  }

  /**
   * Builds the class scope once at authentication time, like the SOMS logged-in
   * user scope.
   */
  @Transactional(readOnly = true)
  public StandardScope resolve(User user) {
    Integer organizationId = user.getOrganization().getId();
    Integer yearId = user.getOrganization().getCurrentAcademicYear() == null
        ? null
        : user.getOrganization().getCurrentAcademicYear().getId();
    if (yearId == null)
      return new StandardScope(List.of(), List.of(), Map.of());
    String role = Objects.toString(user.getRole(), "").toUpperCase(Locale.ROOT);
    if ("ADMIN".equals(role) || "CO_ORDINATOR".equals(role) || "COORDINATOR".equals(role)) {
      if ("ADMIN".equals(role)) {
        return new StandardScope(standards.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId)
            .stream().map(s -> s.getId()).toList(), List.of(), Map.of());
      }
    }
    if (Set.of("TEACHER", "CO_ORDINATOR", "COORDINATOR").contains(role)) {
      List<Integer> ids = assignments.findForUser(user.getId(), organizationId).stream()
          .filter(a -> a.getAcademicYear() != null && yearId.equals(a.getAcademicYear().getId()))
          .map(a -> a.getStandard() == null ? null : a.getStandard().getId())
          .filter(Objects::nonNull).distinct().toList();
      return new StandardScope(ids, List.of(), Map.of());
    }
    List<Student> scopedStudents = students.findAllByOrganization_Id(organizationId).stream()
        .filter(student -> "STUDENT".equals(role)
            ? same(student.getEmail(), user.getEmail())
            : "PARENT".equals(role) && (same(student.getParentEmail(), user.getEmail())
                || same(student.getFatherEmail(), user.getEmail())
                || same(student.getMotherEmail(), user.getEmail())
                || same(student.getParentPhone(), user.getPhone())))
        .toList();
    List<Integer> studentIds = scopedStudents.stream().map(Student::getId).toList();
    if (studentIds.isEmpty())
      return new StandardScope(List.of(), List.of(), Map.of());
    Map<String, List<Integer>> byStudent = new LinkedHashMap<>();
    enrollments.findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(studentIds, organizationId, yearId)
        .forEach(enrollment -> byStudent
            .computeIfAbsent(String.valueOf(enrollment.getStudent().getId()), key -> new ArrayList<>())
            .add(enrollment.getStandard().getId()));
    List<Integer> standardIds = byStudent.values().stream().flatMap(Collection::stream).distinct().toList();
    return new StandardScope(standardIds, studentIds, byStudent);
  }

  public List<Integer> standardIds(Integer organizationId, Integer academicYearId, Integer requestedStudentId) {
    if (!Objects.equals(currentUserService.organizationId(), organizationId)
        || !Objects.equals(currentUserService.academicYearId(), academicYearId))
      return List.of();
    List<Integer> standardIds = currentUserService.accessibleStandardIds();
    if (requestedStudentId == null)
      return standardIds;
    Object raw = currentUserService.accessibleStudentStandardIds().get(String.valueOf(requestedStudentId));
    if (raw instanceof List<?> list) {
      return list.stream().filter(Integer.class::isInstance).map(Integer.class::cast).toList();
    }
    return List.of();
  }

  private boolean same(String first, String second) {
    return first != null && second != null && first.trim().equalsIgnoreCase(second.trim());
  }
}
