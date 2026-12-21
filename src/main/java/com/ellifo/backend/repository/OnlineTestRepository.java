package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTest;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnlineTestRepository extends JpaRepository<OnlineTest, Integer> {
    Optional<OnlineTest> findByPublicTokenAndStatus(String publicToken, String status);
    Optional<OnlineTest> findByIdAndOrganizationId(Integer id, Integer organizationId);
    java.util.List<OnlineTest> findAllByOrganizationIdOrderByCreatedAtDesc(Integer organizationId);
}
