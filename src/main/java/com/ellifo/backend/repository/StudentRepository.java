package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Integer> {
    List<Student> findAllByOrganization_Id(Integer organizationId);
    java.util.Optional<Student> findFirstByOrganization_IdAndEmailIgnoreCase(Integer organizationId, String email);
    long countByOrganization_IdAndStatus(Integer organizationId, String status);
}
