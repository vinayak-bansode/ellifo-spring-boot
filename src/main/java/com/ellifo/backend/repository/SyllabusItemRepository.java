package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SyllabusItemRepository extends JpaRepository<SyllabusItem, Integer> {
    List<SyllabusItem> findAllByOrganizationIdAndSyllabusId(Integer organizationId, Integer syllabusId);
}
