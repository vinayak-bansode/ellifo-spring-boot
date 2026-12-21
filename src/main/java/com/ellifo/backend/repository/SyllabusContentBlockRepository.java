package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusContentBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SyllabusContentBlockRepository extends JpaRepository<SyllabusContentBlock, Integer> {
    List<SyllabusContentBlock> findAllByOrganizationIdAndSyllabusId(Integer organizationId, Integer syllabusId);
}
