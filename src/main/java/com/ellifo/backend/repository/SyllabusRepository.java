package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Syllabus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SyllabusRepository extends JpaRepository<Syllabus, Integer> {
    List<Syllabus> findAllByOrganizationId(Integer organizationId);
    Optional<Syllabus> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
