package com.ellifo.backend.repository;

import com.ellifo.backend.entity.LessonPlanItem;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonPlanItemRepository extends JpaRepository<LessonPlanItem, Integer> {
  List<LessonPlanItem> findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
      Integer organizationId, Integer lessonPlanId);

  Optional<LessonPlanItem> findByIdAndOrganizationIdAndLessonPlanId(
      Integer id, Integer organizationId, Integer lessonPlanId);
}
