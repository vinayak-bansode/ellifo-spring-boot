package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface StudentSubjectRepository extends JpaRepository<StudentSubject, Integer> {
    List<StudentSubject> findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
            Integer organizationId, Integer subjectId, Integer academicYearId);

    @Transactional
    long deleteAllByOrganization_IdAndSubject_IdIn(Integer organizationId, List<Integer> subjectIds);
}
