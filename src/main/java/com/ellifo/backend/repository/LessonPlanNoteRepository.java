package com.ellifo.backend.repository;

import com.ellifo.backend.entity.LessonPlanNote;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonPlanNoteRepository extends JpaRepository<LessonPlanNote, Integer> {
  List<LessonPlanNote> findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(
      Integer organizationId, Integer lessonPlanId);
  List<LessonPlanNote> findAllByOrganizationIdAndLessonPlanIdInOrderByCreatedAt(
      Integer organizationId, java.util.Collection<Integer> lessonPlanIds);
}
