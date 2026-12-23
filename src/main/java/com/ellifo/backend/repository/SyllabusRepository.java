package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Syllabus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusRepository extends JpaRepository<Syllabus, Integer> {
  List<Syllabus> findAllByOrganizationId(Integer organizationId);

  List<Syllabus> findAllByOrganizationIdAndStatusIgnoreCase(Integer organizationId, String status);

  List<Syllabus> findAllByOrganizationIdAndIdIn(Integer organizationId, List<Integer> ids);

  Optional<Syllabus> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
