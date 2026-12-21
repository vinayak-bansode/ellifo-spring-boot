package com.ellifo.backend.repository;
import com.ellifo.backend.entity.LessonPlanAttachment;import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface LessonPlanAttachmentRepository extends JpaRepository<LessonPlanAttachment,Integer>{List<LessonPlanAttachment> findAllByOrganizationIdAndLessonPlanIdOrderBySortOrder(Integer organizationId,Integer lessonPlanId);Optional<LessonPlanAttachment> findByIdAndOrganizationIdAndLessonPlanId(Integer id,Integer organizationId,Integer lessonPlanId);}
