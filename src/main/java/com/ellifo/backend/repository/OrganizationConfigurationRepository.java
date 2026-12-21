package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OrganizationConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationConfigurationRepository extends JpaRepository<OrganizationConfiguration, Integer> {
    java.util.List<OrganizationConfiguration> findAllByOrganization_Id(Integer organizationId);
    Optional<OrganizationConfiguration> findByIdAndOrganization_Id(Integer id,Integer organizationId);
    Optional<OrganizationConfiguration> findByOrganization_IdAndConfigType(
            Integer organizationId, String configType);
}
