package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentTransport;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentTransportRepository extends JpaRepository<StudentTransport, Integer> {
  List<StudentTransport> findAllByOrganizationId(Integer organizationId);

  List<StudentTransport> findAllByOrganizationIdAndStudentIdIn(Integer organizationId, List<Integer> studentIds);

  Optional<StudentTransport> findByStudentIdAndOrganizationId(
      Integer studentId, Integer organizationId);

  List<StudentTransport> findAllByOrganizationIdAndStopIdIn(
      Integer organizationId, List<Integer> stopIds);
}
