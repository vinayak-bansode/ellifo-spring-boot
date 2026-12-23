package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Homework;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HomeworkRepository extends JpaRepository<Homework, Integer> {
  List<Homework> findAllByOrganizationIdAndAcademicYearId(Integer org, Integer year);

  @Query("""
      select h from Homework h
      where h.organizationId = :org and h.academicYearId = :year
        and (:standardId is null or h.standardId = :standardId)
        and (:restricted = false or (h.standardId in :visibleStandards and
          h.status <> com.ellifo.backend.constants.HomeworkStatus.DRAFT))
      order by h.dueDate desc
      """)
  List<Homework> findVisibleForYear(
      @Param("org") Integer organizationId,
      @Param("year") Integer academicYearId,
      @Param("standardId") Integer standardId,
      @Param("restricted") boolean restricted,
      @Param("visibleStandards") List<Integer> visibleStandards);

  List<Homework> findAllByOrganizationId(Integer org);

  Optional<Homework> findByIdAndOrganizationId(Integer id, Integer org);
}
