package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusMapping;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusMappingRepository extends JpaRepository<SyllabusMapping, Integer> {
  List<SyllabusMapping> findAllByOrganizationIdAndAcademicYearId(
      Integer organizationId, Integer academicYearId);

  Optional<SyllabusMapping> findByIdAndOrganizationId(Integer id, Integer organizationId);

  List<SyllabusMapping> findAllByOrganizationIdAndSyllabusId(
      Integer organizationId, Integer syllabusId);
}
