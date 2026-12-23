package com.ellifo.backend.repository;

import com.ellifo.backend.entity.LessonPlanReference;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonPlanReferenceRepository extends JpaRepository<LessonPlanReference, Integer> {
  List<LessonPlanReference> findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
      Integer organizationId, Integer lessonPlanId);
  List<LessonPlanReference> findAllByOrganizationIdAndLessonPlanIdInOrderBySortOrder(
      Integer organizationId, java.util.Collection<Integer> lessonPlanIds);
}
