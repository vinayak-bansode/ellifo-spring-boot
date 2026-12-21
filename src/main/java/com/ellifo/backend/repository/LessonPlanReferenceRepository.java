package com.ellifo.backend.repository;
import com.ellifo.backend.entity.LessonPlanReference;import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface LessonPlanReferenceRepository extends JpaRepository<LessonPlanReference,Integer>{List<LessonPlanReference> findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(Integer organizationId,Integer lessonPlanId);}
