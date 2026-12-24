package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusMappingOverride;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusMappingOverrideRepository
    extends JpaRepository<SyllabusMappingOverride, Integer> {
  List<SyllabusMappingOverride> findAllByOrganizationIdAndMappingId(
      Integer organizationId, Integer mappingId);

  List<SyllabusMappingOverride> findAllByOrganizationIdAndMappingIdIn(
      Integer organizationId, List<Integer> mappingIds);

  java.util.Optional<SyllabusMappingOverride> findByOrganizationIdAndMappingIdAndEntityTypeAndSourceId(
      Integer organizationId, Integer mappingId, String entityType, Integer sourceId);
}
