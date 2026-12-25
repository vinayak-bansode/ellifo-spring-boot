package com.ellifo.backend.repository;

import com.ellifo.backend.entity.AcademicYear;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Integer> {

  List<AcademicYear> findAllByOrganization_Id(Integer organizationId);

  List<AcademicYear> findAllByOrganization_IdAndIdIn(
      Integer organizationId, java.util.Collection<Integer> ids);

  @Query("""
      select y from AcademicYear y
      where y.organization.id = :org
        and (:status is null or y.status = :status)
        and (:fromDate is null or :toDate is null or y.startDate between :fromDate and :toDate)
      order by y.startDate desc
      """)
  List<AcademicYear> findFilteredAcademicYears(
      @Param("org") Integer organizationId,
      @Param("status") com.ellifo.backend.entity.AcademicYearStatus status,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate);

  Optional<AcademicYear> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  Optional<AcademicYear> findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(
      Integer organizationId);

  boolean existsByOrganization_IdAndName(Integer organizationId, String name);

  boolean existsByOrganization_IdAndNameAndActiveTrue(Integer organizationId, String name);
}
