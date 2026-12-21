package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentStandard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentStandardRepository extends JpaRepository<StudentStandard, Integer> {
    List<StudentStandard> findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            Integer standardId,
            Integer organizationId,
            Integer academicYearId
    );

    boolean existsByStudent_IdAndAcademicYear_Id(Integer studentId, Integer academicYearId);

    List<StudentStandard> findAllByStudent_IdAndOrganization_IdOrderByIdDesc(
            Integer studentId,
            Integer organizationId
    );
}
