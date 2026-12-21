package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TransportTrip;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransportTripRepository extends JpaRepository<TransportTrip, Integer> {
    List<TransportTrip> findAllByOrganizationIdAndTripDate(Integer organizationId, LocalDate tripDate);
    Optional<TransportTrip> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
