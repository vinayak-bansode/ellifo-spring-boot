package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Integer> {
  @org.springframework.data.jpa.repository.Query("select o.name from Organization o where o.id = :id")
  java.util.Optional<String> findNameById(@org.springframework.data.repository.query.Param("id") Integer id);

  boolean existsBySlugIgnoreCase(String slug);

  java.util.Optional<Organization> findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(String slug);

  java.util.Optional<Organization> findByPublicTokenAndActiveTrueAndDeletedAtIsNull(
      String publicToken);
}
