package com.ellifo.backend.repository;

import com.ellifo.backend.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RouteStopRepository extends JpaRepository<RouteStop, Integer> {
    List<RouteStop> findAllByOrganizationIdAndRouteIdOrderBySequence(Integer organizationId, Integer routeId);
}
