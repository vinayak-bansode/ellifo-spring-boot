package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusClassCourse;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SyllabusClassCourseRepository extends JpaRepository<SyllabusClassCourse, Integer> {
    List<SyllabusClassCourse> findAllByOrganizationIdAndAcademicYearId(Integer organizationId, Integer academicYearId);
}
