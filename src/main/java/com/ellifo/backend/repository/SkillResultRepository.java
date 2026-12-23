package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SkillResult;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillResultRepository extends JpaRepository<SkillResult, Integer> {
  List<SkillResult> findAllByOrganizationId(Integer organizationId);

  List<SkillResult> findAllByOrganizationIdAndStudentIdAndAcademicYearId(
      Integer organizationId, Integer studentId, Integer academicYearId);

  List<SkillResult> findAllByOrganizationIdAndAcademicYearIdAndStudentIdInAndSkillIdIn(
      Integer organizationId, Integer academicYearId, List<Integer> studentIds, List<Integer> skillIds);

  Optional<SkillResult> findByIdAndOrganizationId(Integer id, Integer organizationId);

  boolean existsBySkillId(Integer skillId);

  Optional<SkillResult>
      findFirstByOrganizationIdAndStudentIdAndSkillIdAndAcademicYearIdAndTermIsNullOrderByUpdatedAtDescIdDesc(
          Integer organizationId, Integer studentId, Integer skillId, Integer academicYearId);

  Optional<SkillResult> findByOrganizationIdAndStudentIdAndSkillIdAndAcademicYearIdAndTerm(
      Integer organizationId,
      Integer studentId,
      Integer skillId,
      Integer academicYearId,
      String term);

  List<SkillResult> findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(
      Integer organizationId, Integer academicYearId);

  List<SkillResult> findAllByOrganizationIdAndStudentIdAndAcademicYearIdOrderByCreatedAtDesc(
      Integer organizationId, Integer studentId, Integer academicYearId);

  List<SkillResult>
      findAllByOrganizationIdAndStudentIdAndAcademicYearIdAndPublishedTrueOrderByCreatedAtDesc(
          Integer organizationId, Integer studentId, Integer academicYearId);

  List<SkillResult> findAllByOrganizationIdAndAcademicYearIdAndPublishedTrueOrderByCreatedAtDesc(
      Integer organizationId, Integer academicYearId);

  long countByOrganizationIdAndSkillId(Integer organizationId, Integer skillId);

  int countByOrganizationIdAndSkillIdAndPublished(
      Integer organizationId, Integer skillId, boolean published);

  List<SkillResult>
      findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(
          Integer organizationId,
          Integer academicYearId,
          Integer studentId,
          List<Integer> skillIds);
}
