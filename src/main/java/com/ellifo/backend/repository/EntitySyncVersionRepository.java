package com.ellifo.backend.repository;

import com.ellifo.backend.entity.EntitySyncVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EntitySyncVersionRepository extends JpaRepository<EntitySyncVersion,Integer> {
    List<EntitySyncVersion> findAllByOrganization_Id(Integer organizationId);
}
