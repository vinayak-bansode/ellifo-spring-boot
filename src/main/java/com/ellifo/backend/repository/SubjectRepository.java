package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SubjectRepository extends JpaRepository<Subject, Integer> {
    java.util.Optional<Subject> findByIdAndOrganization_Id(Integer id, Integer organizationId);

    List<Subject> findAllByOrganization_Id(Integer organizationId);

    List<Subject> findAllByOrganization_IdAndAcademicYear_Id(Integer organizationId, Integer academicYearId);

    List<Subject> findAllByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

    List<Subject> findAllByOrganization_IdAndStandard_IdAndActiveTrueOrderByIdAsc(Integer organizationId,
            Integer standardId);

    List<Subject> findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
            Integer organizationId, Integer standardId, Integer academicYearId);
}
