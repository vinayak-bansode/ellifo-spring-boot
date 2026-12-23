package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Vehicle;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleRepository extends JpaRepository<Vehicle, Integer> {
  List<Vehicle> findAllByOrganizationId(Integer organizationId);

  List<Vehicle> findAllByOrganizationIdAndIdIn(Integer organizationId, List<Integer> ids);

  @Query("""
      select v from Vehicle v
      where v.organizationId = :org
        and (:active is null or v.active = :active)
        and (:query is null or :query = '' or
          lower(concat(coalesce(v.vehicleNumber, ''), ' ', coalesce(v.name, ''))) like concat('%', lower(:query), '%'))
      order by v.vehicleNumber asc
      """)
  List<Vehicle> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("query") String query,
      @Param("active") Boolean active);

  Optional<Vehicle> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
