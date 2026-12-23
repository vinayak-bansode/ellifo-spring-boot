package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Enquiry;
import com.ellifo.backend.constants.EnquirySource;
import com.ellifo.backend.constants.EnquiryStatus;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnquiryRepository extends JpaRepository<Enquiry, Integer> {
  List<Enquiry> findAllByOrganizationId(Integer organizationId);

  @Query("""
      select e from Enquiry e
      where e.organizationId = :org
        and (:status is null or e.status = :status)
        and (:source is null or e.source = :source)
        and (:name is null or lower(concat(concat(coalesce(e.firstName, ''), ' '), coalesce(e.lastName, ''))) like lower(concat('%', :name, '%')))
        and (:phone is null or e.phone like concat('%', :phone, '%'))
      """)
  Page<Enquiry> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("status") EnquiryStatus status,
      @Param("source") EnquirySource source,
      @Param("name") String name,
      @Param("phone") String phone,
      Pageable pageable);

  Optional<Enquiry> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
