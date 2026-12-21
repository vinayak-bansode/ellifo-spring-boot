package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Exam;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ExamRepository extends JpaRepository<Exam,Integer> {
    Optional<Exam> findByIdAndOrganizationIdAndAcademicYearId(Integer id,Integer organizationId,Integer academicYearId);
    List<Exam> findAllByOrganizationIdAndAcademicYearIdAndIdIn(Integer organizationId,Integer academicYearId,List<Integer> ids);
}
