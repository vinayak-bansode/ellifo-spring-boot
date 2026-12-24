package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentStandard;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.transaction.annotation.Transactional;

public interface StudentStandardRepository extends JpaRepository<StudentStandard, Integer> {

    @EntityGraph(attributePaths = {"student"})
    List<StudentStandard> findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            Integer standardId, Integer organizationId, Integer academicYearId);

    @EntityGraph(attributePaths = {"student", "standard"})
    List<StudentStandard> findAllByOrganization_IdAndAcademicYear_Id(
            Integer organizationId, Integer academicYearId);

    @EntityGraph(attributePaths = {"student", "standard"})
    List<StudentStandard> findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(
            List<Integer> standardIds, Integer organizationId, Integer academicYearId);

    @EntityGraph(attributePaths = {"student", "standard"})
    List<StudentStandard> findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
            List<Integer> studentIds, Integer organizationId, Integer academicYearId);

    @EntityGraph(attributePaths = {"student", "standard"})
    List<StudentStandard> findAllByOrganization_IdAndAcademicYear_IdAndStandard_Id(
            Integer organizationId, Integer academicYearId, Integer standardId);

    long countByOrganization_IdAndAcademicYear_IdAndStandard_Id(
            Integer organizationId, Integer academicYearId, Integer standardId);

    @org.springframework.data.jpa.repository.Query("select ss.academicYear.id, ss.standard.id, count(ss.id) from StudentStandard ss where ss.organization.id = :organizationId and ss.academicYear.id in :academicYearIds and ss.standard.id in :standardIds group by ss.academicYear.id, ss.standard.id")
    List<Object[]> countByOrganizationYearsAndStandards(
            @org.springframework.data.repository.query.Param("organizationId") Integer organizationId,
            @org.springframework.data.repository.query.Param("academicYearIds") List<Integer> academicYearIds,
            @org.springframework.data.repository.query.Param("standardIds") List<Integer> standardIds);


    java.util.Optional<StudentStandard> findByIdAndOrganization_Id(
            Integer id, Integer organizationId);

    List<StudentStandard> findAllByOrganization_IdAndIdIn(
            Integer organizationId, java.util.Collection<Integer> ids);

    @EntityGraph(attributePaths = {"student", "standard"})
    List<StudentStandard> findAllByOrganization_IdAndStandard_IdIn(
            Integer organizationId, java.util.Collection<Integer> standardIds);

    long countByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

    @EntityGraph(attributePaths = {"student", "standard"})
    List<StudentStandard> findAllByStandard_IdAndOrganization_IdAndAcademicYear_IdOrderByStudent_RollNumberAsc(
            Integer standardId, Integer organizationId, Integer academicYearId);

    boolean existsByStudent_IdAndOrganization_IdAndAcademicYear_Id(
            Integer studentId, Integer organizationId, Integer academicYearId);

    java.util.Optional<StudentStandard> findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
            Integer studentId, Integer organizationId, Integer academicYearId);

    List<StudentStandard> findAllByStudent_IdAndOrganization_IdOrderByIdDesc(
            Integer studentId, Integer organizationId);

    @Transactional
    long deleteAllByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

    @Transactional
    long deleteAllByOrganization_IdAndStudent_Id(Integer organizationId, Integer studentId);
}
