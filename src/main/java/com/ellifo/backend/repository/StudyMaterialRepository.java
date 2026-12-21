package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudyMaterial;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyMaterialRepository extends JpaRepository<StudyMaterial, Integer> {
  List<StudyMaterial> findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(
      Integer organizationId, Integer academicYearId);

  Optional<StudyMaterial> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
