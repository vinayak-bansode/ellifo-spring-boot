package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudyMaterial;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudyMaterialRepository extends JpaRepository<StudyMaterial, Integer> {
  List<StudyMaterial> findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(
      Integer organizationId, Integer academicYearId);

  @Query("""
      select m from StudyMaterial m
      where m.organizationId = :org and m.academicYearId = :year
        and (:restricted = false or m.standardId in :allowedStandards)
        and (:standard is null or m.standardId = :standard)
        and (:subject is null or m.subjectId = :subject)
        and (:teacher is null or m.createdBy = :teacher)
        and (:search is null or lower(m.title) like lower(concat('%', :search, '%'))
          or lower(coalesce(m.description, '')) like lower(concat('%', :search, '%'))
          or lower(coalesce(m.fileName, '')) like lower(concat('%', :search, '%'))
          or lower(coalesce(m.linkUrl, '')) like lower(concat('%', :search, '%')))
      order by m.createdAt desc
      """)
  List<StudyMaterial> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("year") Integer academicYearId,
      @Param("restricted") boolean restricted,
      @Param("allowedStandards") List<Integer> allowedStandards,
      @Param("standard") Integer standardId,
      @Param("subject") Integer subjectId,
      @Param("teacher") Integer teacherId,
      @Param("search") String search);

  Optional<StudyMaterial> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
