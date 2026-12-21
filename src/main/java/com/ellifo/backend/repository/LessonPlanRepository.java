package com.ellifo.backend.repository;

import com.ellifo.backend.entity.LessonPlan;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonPlanRepository extends JpaRepository<LessonPlan, Integer> {
  List<LessonPlan> findAllByOrganizationIdOrderByPlannedDateDesc(Integer organizationId);

  Optional<LessonPlan> findByIdAndOrganizationId(Integer id, Integer organizationId);
}
