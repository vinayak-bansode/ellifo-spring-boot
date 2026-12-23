package com.ellifo.backend.repository;

import com.ellifo.backend.entity.AcademicPlanner;
import com.ellifo.backend.constants.AcademicPlannerPriority;
import com.ellifo.backend.constants.AcademicPlannerStatus;
import com.ellifo.backend.constants.AcademicPlannerType;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AcademicPlannerRepository extends JpaRepository<AcademicPlanner, Integer> {
  @Query(
      "select p from AcademicPlanner p left join fetch p.creator left join fetch p.academicYear"
          + " where p.organization.id=:org order by p.startDate desc")
  List<AcademicPlanner> findScoped(@Param("org") Integer organizationId);

  @Query("""
      select p from AcademicPlanner p
      left join fetch p.creator left join fetch p.academicYear
      where p.organization.id = :org
        and (:year is null or p.academicYear is null or p.academicYear.id = :year)
        and (:type is null or p.type = :type)
        and (:status is null or p.status = :status)
        and (:priority is null or p.priority = :priority)
        and (:search is null or lower(p.title) like lower(concat('%', :search, '%')) or lower(coalesce(p.body, '')) like lower(concat('%', :search, '%')))
        and (:fromDate is null or p.startDate is null or p.startDate >= :fromDate)
        and (:toDate is null or p.startDate is null or p.startDate <= :toDate)
      order by p.startDate desc
      """)
  List<AcademicPlanner> findFiltered(
      @Param("org") Integer organizationId,
      @Param("year") Integer academicYearId,
      @Param("type") AcademicPlannerType type,
      @Param("status") AcademicPlannerStatus status,
      @Param("priority") AcademicPlannerPriority priority,
      @Param("search") String search,
      @Param("fromDate") Instant fromDate,
      @Param("toDate") Instant toDate);

  @Query(
      value = """
          select p from AcademicPlanner p
          left join fetch p.creator left join fetch p.academicYear
          where p.organization.id = :org
            and (:year is null or p.academicYear is null or p.academicYear.id = :year)
            and (:type is null or p.type = :type)
            and (:status is null or p.status = :status)
            and (:priority is null or p.priority = :priority)
            and (:search is null or lower(p.title) like lower(concat('%', :search, '%')) or lower(coalesce(p.body, '')) like lower(concat('%', :search, '%')))
            and (:fromDate is null or p.startDate is null or p.startDate >= :fromDate)
            and (:toDate is null or p.startDate is null or p.startDate <= :toDate)
          order by p.startDate desc
          """,
      countQuery = """
          select count(p) from AcademicPlanner p
          where p.organization.id = :org
            and (:year is null or p.academicYear is null or p.academicYear.id = :year)
            and (:type is null or p.type = :type)
            and (:status is null or p.status = :status)
            and (:priority is null or p.priority = :priority)
            and (:search is null or lower(p.title) like lower(concat('%', :search, '%')) or lower(coalesce(p.body, '')) like lower(concat('%', :search, '%')))
            and (:fromDate is null or p.startDate is null or p.startDate >= :fromDate)
            and (:toDate is null or p.startDate is null or p.startDate <= :toDate)
          """)
  Page<AcademicPlanner> findFilteredPage(
      @Param("org") Integer organizationId,
      @Param("year") Integer academicYearId,
      @Param("type") AcademicPlannerType type,
      @Param("status") AcademicPlannerStatus status,
      @Param("priority") AcademicPlannerPriority priority,
      @Param("search") String search,
      @Param("fromDate") Instant fromDate,
      @Param("toDate") Instant toDate,
      Pageable pageable);

  @Query("""
      select p from AcademicPlanner p left join fetch p.creator left join fetch p.academicYear
      where p.organization.id = :org
        and p.type = com.ellifo.backend.constants.AcademicPlannerType.Event
        and p.status = com.ellifo.backend.constants.AcademicPlannerStatus.Published
        and p.startDate >= :fromDate and p.startDate <= :toDate
        and (:year is null or p.academicYear.id = :year)
      order by p.startDate
      """)
  List<AcademicPlanner> findUpcomingEvents(
      @Param("org") Integer organizationId, @Param("year") Integer academicYearId,
      @Param("fromDate") Instant fromDate, @Param("toDate") Instant toDate);

  @Query("""
      select p from AcademicPlanner p left join fetch p.creator left join fetch p.academicYear
      where p.organization.id = :org
        and p.status = com.ellifo.backend.constants.AcademicPlannerStatus.Published
        and (:type is null or p.type = :type)
        and p.startDate <= :toDate and coalesce(p.endDate, p.startDate) >= :fromDate
        and (:year is null or p.academicYear.id = :year)
      order by p.startDate
      """)
  List<AcademicPlanner> findPublishedIntersecting(
      @Param("org") Integer organizationId, @Param("year") Integer academicYearId,
      @Param("type") AcademicPlannerType type, @Param("fromDate") Instant fromDate,
      @Param("toDate") Instant toDate);

  @Query(
      "select p from AcademicPlanner p left join fetch p.creator left join fetch p.academicYear"
          + " where p.organization.id=:org and p.id=:id")
  Optional<AcademicPlanner> findScoped(
      @Param("org") Integer organizationId, @Param("id") Integer id);

  List<AcademicPlanner> findAllByOrganization_IdAndIdIn(Integer organizationId, List<Integer> ids);

  long countByOrganization_IdAndAcademicYear_IdAndType(
      Integer organizationId, Integer academicYearId, AcademicPlannerType type);

  long deleteAllByOrganization_IdAndIdIn(Integer organizationId, List<Integer> ids);
}
