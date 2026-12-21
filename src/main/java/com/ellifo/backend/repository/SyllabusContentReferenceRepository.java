package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusContentReference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SyllabusContentReferenceRepository extends JpaRepository<SyllabusContentReference, Integer> {
    List<SyllabusContentReference> findAllByOrganizationIdAndMappingId(Integer organizationId, Integer mappingId);
}
