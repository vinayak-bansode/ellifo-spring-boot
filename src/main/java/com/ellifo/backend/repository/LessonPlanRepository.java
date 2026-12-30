package com.ellifo.backend.repository;

import com.ellifo.backend.constants.LessonPlanStatus;
import com.ellifo.backend.entity.LessonPlan;
import java.util.*;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonPlanRepository extends JpaRepository<LessonPlan, Integer> {
  List<LessonPlan> findAllByOrganizationIdOrderByPlannedDateDesc(Integer organizationId);

  @Query("""
      select p from LessonPlan p
      where p.organizationId = :org
        and (:academicYearId is null or p.academicYearId = :academicYearId)
        and (:status is null or p.status = :status)
        and (:standardId is null or p.standardId = :standardId)
        and (:scopeEnabled = false or p.standardId in :accessibleStandards)
        and (:publishedOnly = false or p.status = com.ellifo.backend.constants.LessonPlanStatus.PUBLISHED)
        and (:subjectId is null or p.subjectId = :subjectId)
        and (:teacherId is null or p.teacherId = :teacherId)
        and (:timetableId is null or p.timetableId = :timetableId)
        and (:fromDate is null or p.plannedDate >= :fromDate)
        and (:toDate is null or p.plannedDate <= :toDate)
        and (:search is null or :search = '' or
          lower(concat(coalesce(p.title, ''), ' ', coalesce(p.description, ''))) like concat('%', lower(:search), '%'))
      order by p.plannedDate desc, p.id desc
      """)
  Page<LessonPlan> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("academicYearId") Integer academicYearId,
      @Param("status") LessonPlanStatus status,
      @Param("standardId") Integer standardId,
      @Param("scopeEnabled") boolean scopeEnabled,
      @Param("accessibleStandards") Collection<Integer> accessibleStandards,
      @Param("publishedOnly") boolean publishedOnly,
      @Param("subjectId") Integer subjectId,
      @Param("teacherId") Integer teacherId,
      @Param("timetableId") Integer timetableId,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate,
      @Param("search") String search,
      Pageable pageable);

  Optional<LessonPlan> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
