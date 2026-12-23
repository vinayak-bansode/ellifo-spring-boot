package com.ellifo.backend.repository;

import com.ellifo.backend.constants.OnlineTestStatus;
import com.ellifo.backend.entity.OnlineTest;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OnlineTestRepository extends JpaRepository<OnlineTest, Integer> {
  Optional<OnlineTest> findByPublicTokenAndStatus(String publicToken, OnlineTestStatus status);

  Optional<OnlineTest> findByIdAndOrganizationId(Integer id, Integer organizationId);

  java.util.List<OnlineTest> findAllByOrganizationIdOrderByCreatedAtDesc(Integer organizationId);

  @Query("""
      select t from OnlineTest t
      where t.organizationId = :org
        and (:standard is null or t.standardId = :standard)
        and (:subject is null or t.subjectId = :subject)
        and (:status is null or t.status = :status)
      order by t.createdAt desc
      """)
  java.util.List<OnlineTest> findFilteredByOrganization(
      @Param("org") Integer organizationId,
      @Param("standard") Integer standardId,
      @Param("subject") Integer subjectId,
      @Param("status") OnlineTestStatus status);
}
