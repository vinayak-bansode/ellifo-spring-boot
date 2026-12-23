package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TripStudent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripStudentRepository extends JpaRepository<TripStudent, Integer> {
  @Query(
      "select s from TripStudent s join TransportTrip t on t.id = s.tripId where s.tripId = :tripId"
          + " and t.organizationId = :organizationId")
  List<TripStudent> findAllForOrganization(
      @Param("tripId") Integer tripId, @Param("organizationId") Integer organizationId);

  @Query("select s from TripStudent s join TransportTrip t on t.id = s.tripId "
      + "where s.tripId in :tripIds and t.organizationId = :organizationId order by s.tripId, s.id")
  List<TripStudent> findAllForTrips(
      @Param("tripIds") List<Integer> tripIds,
      @Param("organizationId") Integer organizationId);
}
