package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusItemRepository extends JpaRepository<SyllabusItem, Integer> {
  List<SyllabusItem> findAllByOrganizationIdAndSyllabusId(
      Integer organizationId, Integer syllabusId);
}
