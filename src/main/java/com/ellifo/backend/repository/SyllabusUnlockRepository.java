package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusUnlock;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusUnlockRepository extends JpaRepository<SyllabusUnlock, Integer> {
  List<SyllabusUnlock> findAllByOrganizationIdAndMappingId(
      Integer organizationId, Integer mappingId);

  java.util.Optional<SyllabusUnlock> findByOrganizationIdAndMappingIdAndItemId(
      Integer organizationId, Integer mappingId, Integer itemId);
}
