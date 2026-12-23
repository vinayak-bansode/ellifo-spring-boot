package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Exam;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExamRepository extends JpaRepository<Exam, Integer> {
  List<Exam> findAllByOrganizationId(Integer organizationId);

  List<Exam> findAllByOrganizationIdAndIdIn(Integer organizationId, List<Integer> ids);

  Optional<Exam> findByIdAndOrganizationId(Integer id, Integer organizationId);

  List<Exam> findAllByOrganizationIdAndAcademicYearId(
      Integer organizationId, Integer academicYearId);

  @Query("""
      select e from Exam e
      where e.organizationId = :org and e.academicYearId = :year
        and (:standard is null or e.standardId = :standard)
        and (:subject is null or e.subjectId = :subject)
        and (:restricted = false or (e.standardId in :allowedStandards and
          e.status <> com.ellifo.backend.constants.ExamStatus.DRAFT))
      order by e.startDate desc
      """)
  List<Exam> findFilteredForYear(
      @Param("org") Integer organizationId,
      @Param("year") Integer academicYearId,
      @Param("standard") Integer standardId,
      @Param("subject") Integer subjectId,
      @Param("restricted") boolean restricted,
      @Param("allowedStandards") List<Integer> allowedStandards);

  Optional<Exam> findByIdAndOrganizationIdAndAcademicYearId(
      Integer id, Integer organizationId, Integer academicYearId);

  List<Exam> findAllByOrganizationIdAndAcademicYearIdAndIdIn(
      Integer organizationId, Integer academicYearId, List<Integer> ids);
}
