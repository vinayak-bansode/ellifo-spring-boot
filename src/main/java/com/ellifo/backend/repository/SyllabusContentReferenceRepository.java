package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusContentReference;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusContentReferenceRepository
    extends JpaRepository<SyllabusContentReference, Integer> {
  List<SyllabusContentReference> findAllByOrganizationIdAndReferrerTypeAndReferrerId(
      Integer organizationId, String referrerType, Integer referrerId);
  List<SyllabusContentReference> findAllByOrganizationIdAndMappingId(
      Integer organizationId, Integer mappingId);

  List<SyllabusContentReference> findAllByOrganizationIdAndMappingIdIn(
      Integer organizationId, List<Integer> mappingIds);

  long countByOrganizationIdAndMappingIdInAndItemId(
      Integer organizationId, List<Integer> mappingIds, Integer itemId);
}
