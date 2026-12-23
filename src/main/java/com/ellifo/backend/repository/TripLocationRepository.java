package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TripLocation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripLocationRepository extends JpaRepository<TripLocation, Long> {
  @Query(
      "select l from TripLocation l join TransportTrip t on t.id = l.tripId where l.tripId ="
          + " :tripId and t.organizationId = :organizationId order by l.recordedAt")
  List<TripLocation> findAllForOrganization(
      @Param("tripId") Integer tripId, @Param("organizationId") Integer organizationId);

  @Query("select l from TripLocation l join TransportTrip t on t.id = l.tripId "
      + "where l.tripId in :tripIds and t.organizationId = :organizationId order by l.tripId, l.recordedAt")
  List<TripLocation> findAllForTrips(
      @Param("tripIds") List<Integer> tripIds,
      @Param("organizationId") Integer organizationId);
}
