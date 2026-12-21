package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TransportRoute;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TransportRouteRepository extends JpaRepository<TransportRoute, Integer> {
    List<TransportRoute> findAllByOrganizationId(Integer organizationId);
    Optional<TransportRoute> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
