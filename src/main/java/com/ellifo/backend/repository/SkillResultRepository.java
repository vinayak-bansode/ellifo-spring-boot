package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SkillResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SkillResultRepository extends JpaRepository<SkillResult, Integer> {
    List<SkillResult> findAllByOrganizationId(Integer organizationId);
    List<SkillResult> findAllByOrganizationIdAndStudentIdAndAcademicYearId(Integer organizationId, Integer studentId, Integer academicYearId);
    Optional<SkillResult> findByIdAndOrganizationId(Integer id, Integer organizationId);
    List<SkillResult> findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(Integer organizationId, Integer academicYearId, Integer studentId, List<Integer> skillIds);
}
