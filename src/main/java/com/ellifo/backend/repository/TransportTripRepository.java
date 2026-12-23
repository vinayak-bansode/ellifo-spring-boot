package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TransportTrip;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransportTripRepository extends JpaRepository<TransportTrip, Integer> {
  @Query("""
      select t from TransportTrip t
      where t.organizationId = :org
        and (:fromDate is null or t.tripDate >= :fromDate)
        and (:toDate is null or t.tripDate <= :toDate)
        and (:status is null or upper(:status) = 'ALL' or upper(t.status) = upper(:status))
        and (:routeId is null or t.routeId = :routeId)
        and (:tripType is null or upper(:tripType) = 'ALL' or upper(t.tripType) = upper(:tripType))
        and (:driverScoped = false or t.driverId = :driverId)
      order by t.tripDate desc, t.startedAt desc
      """)
  Page<TransportTrip> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate,
      @Param("status") String status,
      @Param("routeId") Integer routeId,
      @Param("tripType") String tripType,
      @Param("driverScoped") boolean driverScoped,
      @Param("driverId") Integer driverId,
      Pageable pageable);

  List<TransportTrip> findAllByOrganizationIdAndTripDate(
      Integer organizationId, LocalDate tripDate);

  Optional<TransportTrip> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
