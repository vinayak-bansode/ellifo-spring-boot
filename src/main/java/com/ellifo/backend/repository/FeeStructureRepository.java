package com.ellifo.backend.repository;

import com.ellifo.backend.entity.FeeStructure;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeStructureRepository extends JpaRepository<FeeStructure, Integer> {
  List<FeeStructure> findAllByOrganization_Id(Integer organizationId);

  Optional<FeeStructure> findByIdAndOrganization_Id(Integer id, Integer organizationId);
}
