package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Standard;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StandardRepository extends JpaRepository<Standard, Integer> {

  List<Standard> findAllByOrganization_IdAndAcademicYear_Id(
      Integer organizationId, Integer academicYearId);

  List<Standard> findAllByOrganization_IdAndAcademicYear_IdIn(
      Integer organizationId, java.util.Collection<Integer> academicYearIds);

  List<Standard> findAllByOrganization_IdAndAcademicYear_IdAndClassNameIgnoreCase(
      Integer organizationId, Integer academicYearId, String className);

  Optional<Standard> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  List<Standard> findAllByOrganization_IdAndIdIn(
      Integer organizationId, java.util.Collection<Integer> ids);

  boolean existsByOrganization_IdAndAcademicYear_IdAndClassNameAndSectionAndStream(
      Integer organizationId,
      Integer academicYearId,
      String className,
      String section,
      String stream);
}
