package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentTransport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentTransportRepository extends JpaRepository<StudentTransport, Integer> {
    List<StudentTransport> findAllByOrganizationId(Integer organizationId);
    Optional<StudentTransport> findByStudentIdAndOrganizationId(Integer studentId, Integer organizationId);
}
