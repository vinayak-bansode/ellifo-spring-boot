package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Enquiry;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnquiryRepository extends JpaRepository<Enquiry, Integer> {
  List<Enquiry> findAllByOrganizationId(Integer organizationId);

  Optional<Enquiry> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
