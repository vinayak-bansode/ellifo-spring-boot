package com.ellifo.backend.repository;

import com.ellifo.backend.entity.EntitySyncVersion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntitySyncVersionRepository extends JpaRepository<EntitySyncVersion, Integer> {
  List<EntitySyncVersion> findAllByOrganization_Id(Integer organizationId);
}
