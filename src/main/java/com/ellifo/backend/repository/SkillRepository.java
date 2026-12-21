package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Skill;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, Integer> {
  List<Skill> findAllByOrganizationIdAndDeletedAtIsNull(Integer organizationId);

  Optional<Skill> findByIdAndOrganizationIdAndDeletedAtIsNull(Integer id, Integer organizationId);

  List<Skill> findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(
      List<Integer> ids, Integer organizationId);
}
