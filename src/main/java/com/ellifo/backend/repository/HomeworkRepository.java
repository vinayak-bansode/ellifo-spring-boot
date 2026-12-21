package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Homework;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HomeworkRepository extends JpaRepository<Homework, Integer> {
  List<Homework> findAllByOrganizationIdAndAcademicYearId(Integer org, Integer year);

  List<Homework> findAllByOrganizationId(Integer org);

  Optional<Homework> findByIdAndOrganizationId(Integer id, Integer org);
}
