package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TransportRoute;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransportRouteRepository extends JpaRepository<TransportRoute, Integer> {
  List<TransportRoute> findAllByOrganizationId(Integer organizationId);

  @Query("""
      select r from TransportRoute r
      where r.organizationId = :org
        and (:active is null or r.active = :active)
        and (:query is null or :query = '' or
          lower(concat(coalesce(r.name, ''), ' ', coalesce(r.code, ''))) like concat('%', lower(:query), '%'))
      order by r.name asc
      """)
  List<TransportRoute> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("query") String query,
      @Param("active") Boolean active);

  List<TransportRoute> findAllByOrganizationIdAndIdIn(Integer organizationId, List<Integer> ids);

  Optional<TransportRoute> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
