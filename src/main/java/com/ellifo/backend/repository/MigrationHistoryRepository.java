package com.ellifo.backend.repository;

import com.ellifo.backend.entity.MigrationHistory;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MigrationHistoryRepository extends JpaRepository<MigrationHistory, Integer> {
  List<MigrationHistory> findAllByOrganizationIdOrderByCreatedAtDesc(Integer organizationId);

  List<MigrationHistory> findAllByOrganizationIdAndTypeOrderByCreatedAtDesc(
      Integer organizationId, String type);

  List<MigrationHistory> findAllByOrganizationIdAndStatusOrderByCreatedAtDesc(
      Integer organizationId, String status);

  Optional<MigrationHistory> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
