package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Exam;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamRepository extends JpaRepository<Exam, Integer> {
  List<Exam> findAllByOrganizationId(Integer organizationId);

  Optional<Exam> findByIdAndOrganizationId(Integer id, Integer organizationId);

  List<Exam> findAllByOrganizationIdAndAcademicYearId(
      Integer organizationId, Integer academicYearId);

  Optional<Exam> findByIdAndOrganizationIdAndAcademicYearId(
      Integer id, Integer organizationId, Integer academicYearId);

  List<Exam> findAllByOrganizationIdAndAcademicYearIdAndIdIn(
      Integer organizationId, Integer academicYearId, List<Integer> ids);
}
