package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Subject;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface SubjectRepository extends JpaRepository<Subject, Integer> {
  java.util.Optional<Subject> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  @EntityGraph(attributePaths = {"organization", "standard", "academicYear"})
  List<Subject> findAllByOrganization_Id(Integer organizationId);

  @EntityGraph(attributePaths = {"organization", "standard", "academicYear"})
  List<Subject> findAllByOrganization_IdAndIdIn(
      Integer organizationId, java.util.Collection<Integer> ids);

  @EntityGraph(attributePaths = {"organization", "standard", "academicYear"})
  List<Subject> findAllByOrganization_IdAndAcademicYear_Id(
      Integer organizationId, Integer academicYearId);

  @EntityGraph(attributePaths = {"organization", "standard", "academicYear"})
  List<Subject> findAllByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

  @EntityGraph(attributePaths = {"organization", "standard", "academicYear"})
  List<Subject> findAllByOrganization_IdAndStandard_IdAndActiveTrueOrderByIdAsc(
      Integer organizationId, Integer standardId);

  @EntityGraph(attributePaths = {"organization", "standard", "academicYear"})
  List<Subject> findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
      Integer organizationId, Integer standardId, Integer academicYearId);
}
