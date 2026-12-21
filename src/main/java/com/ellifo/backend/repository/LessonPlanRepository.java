package com.ellifo.backend.repository;
import com.ellifo.backend.entity.LessonPlan;import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface LessonPlanRepository extends JpaRepository<LessonPlan,Integer>{List<LessonPlan> findAllByOrganizationIdOrderByPlannedDateDesc(Integer organizationId);Optional<LessonPlan> findByIdAndOrganizationId(Integer id,Integer organizationId);}
