package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusClassCourse;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusClassCourseRepository extends JpaRepository<SyllabusClassCourse, Integer> {
  List<SyllabusClassCourse> findAllByOrganizationIdAndAcademicYearId(
      Integer organizationId, Integer academicYearId);
}
