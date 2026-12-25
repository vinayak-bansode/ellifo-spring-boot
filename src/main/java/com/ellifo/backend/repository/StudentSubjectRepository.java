package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentSubject;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.transaction.annotation.Transactional;

public interface StudentSubjectRepository extends JpaRepository<StudentSubject, Integer> {
  @EntityGraph(attributePaths = {"student", "subject"})
  List<StudentSubject> findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
      Integer organizationId, Integer subjectId, Integer academicYearId);

  List<StudentSubject> findAllByOrganization_IdAndStudent_IdInAndAcademicYear_Id(
      Integer organizationId, List<Integer> studentIds, Integer academicYearId);

  @Transactional
  long deleteAllByOrganization_IdAndSubject_IdIn(Integer organizationId, List<Integer> subjectIds);
}
