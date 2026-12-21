package com.ellifo.backend.repository;

import com.ellifo.backend.entity.PromotionRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PromotionRuleRepository extends JpaRepository<PromotionRule, Integer> {
    List<PromotionRule> findAllByOrganizationId(Integer organizationId);
    void deleteAllByOrganizationIdAndStandardIdIn(Integer organizationId, List<Integer> standardIds);
}
