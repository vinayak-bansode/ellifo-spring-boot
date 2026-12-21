package com.ellifo.backend.repository;
import com.ellifo.backend.entity.Notification;import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.Optional;
public interface NotificationRepository extends JpaRepository<Notification,Integer>{List<Notification> findAllByOrganization_IdOrderByCreatedAtDesc(Integer orgId);Optional<Notification> findByIdAndOrganization_Id(Integer id,Integer orgId);}
