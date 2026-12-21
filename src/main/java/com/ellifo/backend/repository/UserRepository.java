package com.ellifo.backend.repository;

import com.ellifo.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserRepository extends JpaRepository<User, Integer> {
    java.util.Optional<User> findByIdAndOrganization_Id(Integer id, Integer organizationId);
    List<User> findAllByOrganization_IdAndEmailIgnoreCase(Integer organizationId, String email);

    // Pre-authentication identity lookup when no organization has been selected.
    List<User> findAllByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByOrganization_IdAndRoleAndActiveTrue(Integer organizationId, String role);

    List<User> findAllByOrganization_Id(Integer organizationId);

    List<User> findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(
            Integer organizationId, List<String> excludedRoles);
}
