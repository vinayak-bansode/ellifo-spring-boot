package com.ellifo.backend.repository;

import com.ellifo.backend.entity.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Integer> {
  @Query("select u.organization.id, count(u.id) from User u where upper(u.role) = 'TEACHER' group by u.organization.id")
  List<Object[]> countTeachersGroupedByOrganization();
  @Query("select u.organization.id, u.email from User u where upper(u.role) = 'ADMIN' order by u.id")
  List<Object[]> findOrganizationOwnerEmails();
  java.util.Optional<User> findFirstByOrganization_IdAndRoleIgnoreCaseOrderByIdAsc(
      Integer organizationId, String role);
  java.util.Optional<User> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  List<User> findAllByOrganization_IdAndEmailIgnoreCase(Integer organizationId, String email);

  List<User> findAllByOrganization_IdAndEmailIgnoreCaseIn(
      Integer organizationId, java.util.Collection<String> emails);

  // Pre-authentication identity lookup when no organization has been selected.
  List<User> findAllByEmailIgnoreCase(String email);

  boolean existsByEmailIgnoreCase(String email);

  long countByOrganization_IdAndRoleAndActiveTrue(Integer organizationId, String role);
  long countByOrganization_Id(Integer organizationId);
  long countByOrganization_IdAndRoleIgnoreCase(Integer organizationId, String role);

  List<User> findAllByOrganization_Id(Integer organizationId);
  List<User> findAllByOrganization_IdAndFcmToken(Integer organizationId, String fcmToken);
  List<User> findAllByOrganization_IdAndRoleIgnoreCase(Integer organizationId, String role);

  List<User> findAllByOrganization_IdAndIdIn(Integer organizationId, java.util.Collection<Integer> ids);

  List<User> findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(
      Integer organizationId, List<String> excludedRoles);
}
