package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Notification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {
  List<Notification> findAllByOrganization_IdOrderByCreatedAtDesc(Integer orgId);

  Optional<Notification> findByIdAndOrganization_Id(Integer id, Integer orgId);
}
