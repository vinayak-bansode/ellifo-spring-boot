package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Integer> {
    List<Skill> findAllByOrganizationIdAndDeletedAtIsNull(Integer organizationId);
    Optional<Skill> findByIdAndOrganizationIdAndDeletedAtIsNull(Integer id, Integer organizationId);
    List<Skill> findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(List<Integer> ids, Integer organizationId);
}
