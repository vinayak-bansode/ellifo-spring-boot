package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Attendance;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface AttendanceRepository extends JpaRepository<Attendance, Integer> {
    boolean existsByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);


    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            Integer organizationId, Integer academicYearId, LocalDate startDate, LocalDate endDate);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            Integer organizationId,
            Integer standardId,
            Integer academicYearId,
            LocalDate startDate,
            LocalDate endDate);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            Integer organizationId,
            Collection<Integer> standardIds,
            Integer academicYearId,
            LocalDate startDate,
            LocalDate endDate);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetween(
            Integer organizationId,
            Integer standardId,
            Integer academicYearId,
            LocalDate startDate,
            LocalDate endDate);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDate(
            Integer organizationId, Integer academicYearId, LocalDate attendanceDate);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
            Integer organizationId, Integer studentId, Integer academicYearId);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    Optional<Attendance> findByIdAndOrganization_Id(Integer id, Integer organizationId);

    @EntityGraph(attributePaths = { "student", "organization", "standard", "academicYear" })
    List<Attendance> findAllByOrganization_IdAndStudent_IdAndAttendanceDateBetween(
            Integer organizationId, Integer studentId, LocalDate startDate, LocalDate endDate);

  @EntityGraph(attributePaths = "student")
  List<Attendance> findAllByOrganization_IdAndStudent_IdInAndAttendanceDateBetween(
      Integer organizationId, Collection<Integer> studentIds, LocalDate startDate, LocalDate endDate);

    long deleteAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDate(
            Integer organizationId, Integer standardId, Integer academicYearId, LocalDate attendanceDate);
}
