package com.ellifo.backend.repository;

import com.ellifo.backend.entity.DocTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocTemplateRepository extends JpaRepository<DocTemplate, Integer> {
  List<DocTemplate> findAllByOrganizationIdIsNullOrOrganizationId(Integer organizationId);

  Optional<DocTemplate> findByIdAndOrganizationId(Integer id, Integer organizationId);

  Optional<DocTemplate> findByIdAndOrganizationIdIsNullOrIdAndOrganizationId(
      Integer id, Integer idForOrg, Integer organizationId);
}
