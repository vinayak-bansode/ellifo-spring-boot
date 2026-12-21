package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentStandard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import org.springframework.transaction.annotation.Transactional;

public interface StudentStandardRepository extends JpaRepository<StudentStandard, Integer> {

        List<StudentStandard> findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                        Integer standardId,
                        Integer organizationId,
                        Integer academicYearId);

        List<StudentStandard> findAllByOrganization_IdAndAcademicYear_Id(Integer organizationId, Integer academicYearId);
        List<StudentStandard> findAllByOrganization_IdAndAcademicYear_IdAndStandard_Id(Integer organizationId, Integer academicYearId, Integer standardId);
        long countByOrganization_IdAndAcademicYear_IdAndStandard_Id(Integer organizationId, Integer academicYearId, Integer standardId);
        java.util.Optional<StudentStandard> findByIdAndOrganization_Id(Integer id, Integer organizationId);
        long countByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

        List<StudentStandard> findAllByStandard_IdAndOrganization_IdAndAcademicYear_IdOrderByStudent_RollNumberAsc(
                        Integer standardId, Integer organizationId, Integer academicYearId);

        boolean existsByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                        Integer studentId, Integer organizationId, Integer academicYearId);

        java.util.Optional<StudentStandard> findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                        Integer studentId, Integer organizationId, Integer academicYearId);

        List<StudentStandard> findAllByStudent_IdAndOrganization_IdOrderByIdDesc(
                        Integer studentId,
                        Integer organizationId);

        @Transactional
        long deleteAllByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

        @Transactional
        long deleteAllByOrganization_IdAndStudent_Id(Integer organizationId, Integer studentId);
}
