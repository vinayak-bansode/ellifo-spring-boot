package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Admission;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdmissionRepository extends JpaRepository<Admission, Integer> {
  List<Admission> findAllByOrganizationId(Integer organizationId);

  Optional<Admission> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
