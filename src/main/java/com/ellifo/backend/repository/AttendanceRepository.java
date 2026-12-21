package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Attendance;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository extends JpaRepository<Attendance, Integer> {
  List<Attendance>
      findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
          Integer organizationId, Integer academicYearId, LocalDate startDate, LocalDate endDate);

  List<Attendance>
      findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
          Integer organizationId,
          Integer standardId,
          Integer academicYearId,
          LocalDate startDate,
          LocalDate endDate);

  List<Attendance>
      findAllByOrganization_IdAndStandard_IdInAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
          Integer organizationId,
          Collection<Integer> standardIds,
          Integer academicYearId,
          LocalDate startDate,
          LocalDate endDate);

  List<Attendance> findAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDateBetween(
      Integer organizationId,
      Integer standardId,
      Integer academicYearId,
      LocalDate startDate,
      LocalDate endDate);

  List<Attendance> findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDate(
      Integer organizationId, Integer academicYearId, LocalDate attendanceDate);

  List<Attendance> findAllByOrganization_IdAndStudent_IdAndAcademicYear_IdOrderByAttendanceDateDesc(
      Integer organizationId, Integer studentId, Integer academicYearId);

  Optional<Attendance> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  List<Attendance> findAllByOrganization_IdAndStudent_IdAndAttendanceDateBetween(
      Integer organizationId, Integer studentId, LocalDate startDate, LocalDate endDate);

  long deleteAllByOrganization_IdAndStandard_IdAndAcademicYear_IdAndAttendanceDate(
      Integer organizationId, Integer standardId, Integer academicYearId, LocalDate attendanceDate);
}
