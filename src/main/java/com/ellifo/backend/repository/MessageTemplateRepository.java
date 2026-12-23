package com.ellifo.backend.repository;

import com.ellifo.backend.constants.MessageChannel;
import com.ellifo.backend.entity.MessageTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageTemplateRepository extends JpaRepository<MessageTemplate, Integer> {
  List<MessageTemplate> findAllByOrganizationIdOrderByNameAsc(Integer organizationId);

  @Query("""
      select t from MessageTemplate t
      where t.organizationId = :org
        and (:channel is null or t.channel = :channel)
        and (:active is null or t.active = :active)
      order by t.name asc
      """)
  List<MessageTemplate> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("channel") MessageChannel channel,
      @Param("active") Boolean active);

  Optional<MessageTemplate> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
