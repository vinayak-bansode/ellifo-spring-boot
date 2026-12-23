package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Student;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Integer> {
  @Query("select s.organization.id, count(s.id) from Student s group by s.organization.id")
  List<Object[]> countStudentsGroupedByOrganization();
  long countByOrganization_Id(Integer organizationId);
  List<Student> findAllByOrganization_Id(Integer organizationId);

  @Query("""
      select s from Student s
      where s.organization.id = :org and (
        lower(coalesce(s.firstName, '')) like lower(concat('%', :query, '%')) or
        lower(coalesce(s.lastName, '')) like lower(concat('%', :query, '%')) or
        lower(coalesce(s.email, '')) like lower(concat('%', :query, '%')) or
        lower(coalesce(s.phone, '')) like lower(concat('%', :query, '%')) or
        lower(coalesce(s.rollNumber, '')) like lower(concat('%', :query, '%')) or
        lower(coalesce(s.admissionNumber, '')) like lower(concat('%', :query, '%')))
      """)
  List<Student> searchByOrganization(
      @Param("org") Integer organizationId, @Param("query") String query);

  List<Student> findAllByOrganization_IdAndIdIn(Integer organizationId, List<Integer> ids);

  java.util.Optional<Student> findFirstByOrganization_IdAndEmailIgnoreCase(
      Integer organizationId, String email);

  List<Student> findAllByOrganization_IdAndParentEmailIgnoreCase(
      Integer organizationId, String parentEmail);

  java.util.Optional<Student> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  java.util.Optional<Student> findFirstByOrganization_IdAndRollNumberIgnoreCase(
      Integer organizationId, String rollNumber);

  List<Student> findAllByOrganization_IdAndStatusIgnoreCase(Integer organizationId, String status);

  long countByOrganization_IdAndStatus(Integer organizationId, String status);
}
