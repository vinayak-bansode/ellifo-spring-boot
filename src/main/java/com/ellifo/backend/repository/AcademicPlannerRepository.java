package com.ellifo.backend.repository;

import com.ellifo.backend.entity.AcademicPlanner;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AcademicPlannerRepository extends JpaRepository<AcademicPlanner, Integer> {
  @Query(
      "select p from AcademicPlanner p left join fetch p.creator left join fetch p.academicYear"
          + " where p.organization.id=:org order by p.startDate desc")
  List<AcademicPlanner> findScoped(@Param("org") Integer organizationId);

  @Query(
      "select p from AcademicPlanner p left join fetch p.creator left join fetch p.academicYear"
          + " where p.organization.id=:org and p.id=:id")
  Optional<AcademicPlanner> findScoped(
      @Param("org") Integer organizationId, @Param("id") Integer id);

  List<AcademicPlanner> findAllByOrganization_IdAndIdIn(Integer organizationId, List<Integer> ids);

  long deleteAllByOrganization_IdAndIdIn(Integer organizationId, List<Integer> ids);
}
