package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TripStop;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripStopRepository extends JpaRepository<TripStop, Integer> {
  @Query(
      "select s from TripStop s join TransportTrip t on t.id = s.tripId where s.tripId = :tripId"
          + " and t.organizationId = :organizationId order by s.sequence")
  List<TripStop> findAllForOrganization(
      @Param("tripId") Integer tripId, @Param("organizationId") Integer organizationId);
}
