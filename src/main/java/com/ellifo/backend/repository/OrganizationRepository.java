package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Integer> {
  boolean existsBySlugIgnoreCase(String slug);

  java.util.Optional<Organization> findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(String slug);

  java.util.Optional<Organization> findByPublicTokenAndActiveTrueAndDeletedAtIsNull(
      String publicToken);
}
