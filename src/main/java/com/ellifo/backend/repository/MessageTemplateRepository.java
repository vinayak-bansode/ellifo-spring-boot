package com.ellifo.backend.repository;

import com.ellifo.backend.entity.MessageTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageTemplateRepository extends JpaRepository<MessageTemplate, Integer> {
  List<MessageTemplate> findAllByOrganizationIdOrderByNameAsc(Integer organizationId);

  Optional<MessageTemplate> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
