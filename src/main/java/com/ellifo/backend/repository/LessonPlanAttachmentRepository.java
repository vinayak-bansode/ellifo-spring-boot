package com.ellifo.backend.repository;

import com.ellifo.backend.entity.LessonPlanAttachment;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonPlanAttachmentRepository
    extends JpaRepository<LessonPlanAttachment, Integer> {
  List<LessonPlanAttachment> findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(
      Integer organizationId, Integer lessonPlanId);
  List<LessonPlanAttachment> findAllByOrganizationIdAndLessonPlanIdInOrderBySortOrder(
      Integer organizationId, java.util.Collection<Integer> lessonPlanIds);

  Optional<LessonPlanAttachment> findByIdAndOrganizationIdAndLessonPlanId(
      Integer id, Integer organizationId, Integer lessonPlanId);
}
