package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Integer> {
    List<Vehicle> findAllByOrganizationId(Integer organizationId);
    Optional<Vehicle> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
