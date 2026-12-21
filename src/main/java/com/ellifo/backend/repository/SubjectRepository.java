package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SubjectRepository extends JpaRepository<Subject, Integer> {
    List<Subject> findAllByOrganization_Id(Integer organizationId);
}
