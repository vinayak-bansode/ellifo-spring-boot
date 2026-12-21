package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SubjectAttendance;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectAttendanceRepository extends JpaRepository<SubjectAttendance, Integer> {
  List<SubjectAttendance>
      findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
          Integer organizationId,
          Integer standardId,
          Integer subjectId,
          Integer academicYearId,
          LocalDate startDate,
          LocalDate endDate);

  List<SubjectAttendance>
      findAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDateAndSlot(
          Integer organizationId,
          Integer standardId,
          Integer subjectId,
          Integer academicYearId,
          LocalDate attendanceDate,
          Integer slot);

  Optional<SubjectAttendance> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  List<SubjectAttendance> findAllByOrganization_IdAndStudent_IdOrderByAttendanceDateDesc(
      Integer organizationId, Integer studentId);

  long deleteAllByOrganization_IdAndStandard_IdAndSubject_IdAndAcademicYear_IdAndAttendanceDate(
      Integer organizationId,
      Integer standardId,
      Integer subjectId,
      Integer academicYearId,
      LocalDate attendanceDate);
}
