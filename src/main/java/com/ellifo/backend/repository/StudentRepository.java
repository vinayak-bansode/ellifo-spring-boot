package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Student;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Integer> {
  List<Student> findAllByOrganization_Id(Integer organizationId);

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
