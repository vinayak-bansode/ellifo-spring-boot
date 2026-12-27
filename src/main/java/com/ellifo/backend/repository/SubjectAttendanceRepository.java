package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SubjectAttendance;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface SubjectAttendanceRepository extends JpaRepository<SubjectAttendance, Integer> {
  boolean existsByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

  @EntityGraph(attributePaths = {"student", "organization", "standard", "academicYear", "subject"})
  List<SubjectAttendance>
      findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
          Integer organizationId,
          Integer standardId,
          Integer subjectId,
          Integer academicYearId,
          LocalDate startDate,
          LocalDate endDate);

  @EntityGraph(attributePaths = {"student", "organization", "standard", "academicYear", "subject"})
  List<SubjectAttendance>
      findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateAndSlot(
          Integer organizationId,
          Integer standardId,
          Integer subjectId,
          Integer academicYearId,
          LocalDate attendanceDate,
          Integer slot);

  @EntityGraph(attributePaths = {"student", "organization", "standard", "academicYear", "subject"})
  Optional<SubjectAttendance> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  @EntityGraph(attributePaths = {"student", "organization", "standard", "academicYear", "subject"})
  List<SubjectAttendance> findAllByOrganization_IdAndStudent_IdOrderByAttendanceDateDesc(
      Integer organizationId, Integer studentId);

  @EntityGraph(attributePaths = {"student", "organization", "standard", "academicYear", "subject"})
  List<SubjectAttendance> findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
      Integer organizationId, Integer studentId, Integer academicYearId);

  long deleteAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDate(
      Integer organizationId,
      Integer standardId,
      Integer subjectId,
      Integer academicYearId,
      LocalDate attendanceDate);

  long deleteAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateAndSlot(
      Integer organizationId,
      Integer standardId,
      Integer subjectId,
      Integer academicYearId,
      LocalDate attendanceDate,
      Integer slot);
}
