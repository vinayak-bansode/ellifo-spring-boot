package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TeacherStandardSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TeacherStandardSubjectRepository extends JpaRepository<TeacherStandardSubject, Integer> {
    List<TeacherStandardSubject> findAllByOrganization_Id(Integer organizationId);
    boolean existsByOrganization_IdAndUser_IdAndStandard_IdAndClassTeacherTrue(
            Integer organizationId,
            Integer userId,
            Integer standardId
    );
}
