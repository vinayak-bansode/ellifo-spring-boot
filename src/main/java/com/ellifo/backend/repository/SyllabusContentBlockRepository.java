package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusContentBlock;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusContentBlockRepository
    extends JpaRepository<SyllabusContentBlock, Integer> {
  List<SyllabusContentBlock> findAllByOrganizationIdAndSyllabusId(
      Integer organizationId, Integer syllabusId);

  long countByOrganizationIdAndSyllabusIdAndItemIdAndStatus(
      Integer organizationId, Integer syllabusId, Integer itemId, String status);
}
