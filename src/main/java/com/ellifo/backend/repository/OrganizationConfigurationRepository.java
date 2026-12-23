package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OrganizationConfiguration;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrganizationConfigurationRepository
    extends JpaRepository<OrganizationConfiguration, Integer> {
  List<OrganizationConfiguration> findAllByOrganization_IdAndConfigTypeAndActive(
      Integer organizationId, String configType, boolean active);

  List<OrganizationConfiguration> findAllByOrganization_IdAndConfigType(
      Integer organizationId, String configType);

  List<OrganizationConfiguration> findAllByOrganization_IdAndActive(
      Integer organizationId, boolean active);
  java.util.List<OrganizationConfiguration> findAllByOrganization_Id(Integer organizationId);

  Optional<OrganizationConfiguration> findByIdAndOrganization_Id(
      Integer id, Integer organizationId);

  Optional<OrganizationConfiguration> findByOrganization_IdAndConfigType(
      Integer organizationId, String configType);
}
