package com.ellifo.backend.repository;

import com.ellifo.backend.entity.RouteStop;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RouteStopRepository extends JpaRepository<RouteStop, Integer> {
  List<RouteStop> findAllByOrganizationIdAndRouteIdOrderBySequence(
      Integer organizationId, Integer routeId);

  List<RouteStop> findAllByOrganizationIdAndRouteIdInOrderBySequence(
      Integer organizationId, List<Integer> routeIds);
}
