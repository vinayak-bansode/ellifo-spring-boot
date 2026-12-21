package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusMappingOverride;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SyllabusMappingOverrideRepository extends JpaRepository<SyllabusMappingOverride, Integer> {
    List<SyllabusMappingOverride> findAllByOrganizationIdAndMappingId(Integer organizationId, Integer mappingId);
}
