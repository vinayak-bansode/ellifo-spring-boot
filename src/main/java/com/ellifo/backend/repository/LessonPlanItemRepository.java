package com.ellifo.backend.repository;
import com.ellifo.backend.entity.LessonPlanItem;import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface LessonPlanItemRepository extends JpaRepository<LessonPlanItem,Integer>{List<LessonPlanItem> findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(Integer organizationId,Integer lessonPlanId);Optional<LessonPlanItem> findByIdAndOrganizationIdAndLessonPlanId(Integer id,Integer organizationId,Integer lessonPlanId);}
