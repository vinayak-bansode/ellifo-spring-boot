package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Teacher;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface TeacherRepository extends JpaRepository<Teacher, Integer> {
  Optional<Teacher> findByUser_IdAndOrganization_Id(Integer userId, Integer organizationId);

  @EntityGraph(attributePaths = {"user", "organization", "replacementUser"})
  List<Teacher> findAllByOrganization_Id(Integer organizationId);

  @EntityGraph(attributePaths = {"user", "organization", "replacementUser"})
  List<Teacher> findAllByOrganization_IdOrderByUser_FirstNameAsc(Integer organizationId);
}
