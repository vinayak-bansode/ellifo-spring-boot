package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Notification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {
  List<Notification> findAllByOrganization_IdOrderByCreatedAtDesc(Integer orgId);

  @Query("select n from Notification n where n.organization.id = :org and (:type is null or n.type = :type)")
  Page<Notification> findFilteredByOrganization(
      @Param("org") Integer organizationId, @Param("type") String type, Pageable pageable);

  Optional<Notification> findByIdAndOrganization_Id(Integer id, Integer orgId);
}
