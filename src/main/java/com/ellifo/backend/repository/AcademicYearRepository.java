package com.ellifo.backend.repository;

import com.ellifo.backend.entity.AcademicYear;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Integer> {

    List<AcademicYear> findAllByOrganization_Id(Integer organizationId);

    Optional<AcademicYear> findByIdAndOrganization_Id(Integer id, Integer organizationId);

    Optional<AcademicYear> findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(Integer organizationId);

    boolean existsByOrganization_IdAndName(Integer organizationId, String name);
}
