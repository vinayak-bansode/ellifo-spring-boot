package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Admission;
import com.ellifo.backend.constants.AdmissionStatus;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdmissionRepository extends JpaRepository<Admission, Integer> {
  List<Admission> findAllByOrganizationId(Integer organizationId);

  @Query("""
      select a from Admission a
      where a.organizationId = :org
        and (:status is null or a.status = :status)
        and (:classApplied is null or lower(a.classApplied) = lower(:classApplied))
        and (:academicYearId is null or a.academicYearId = :academicYearId)
        and (:search is null or
          lower(concat(concat(coalesce(a.firstName, ''), ' '), coalesce(a.lastName, ''))) like lower(concat('%', :search, '%')) or
          lower(a.phone) like lower(concat('%', :search, '%')))
        and (:search is not null or
          (:name is null or lower(concat(concat(coalesce(a.firstName, ''), ' '), coalesce(a.lastName, ''))) like lower(concat('%', :name, '%'))))
        and (:search is not null or (:phone is null or lower(a.phone) like lower(concat('%', :phone, '%'))))
      """)
  Page<Admission> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("status") AdmissionStatus status,
      @Param("classApplied") String classApplied,
      @Param("academicYearId") Integer academicYearId,
      @Param("name") String name,
      @Param("phone") String phone,
      @Param("search") String search,
      Pageable pageable);

  Optional<Admission> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
