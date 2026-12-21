package com.ellifo.backend.repository;
import com.ellifo.backend.entity.LessonPlanNote;import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface LessonPlanNoteRepository extends JpaRepository<LessonPlanNote,Integer>{List<LessonPlanNote> findAllByOrganizationIdAndLessonPlanIdOrderByCreatedAt(Integer organizationId,Integer lessonPlanId);}
