package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentFee;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StudentFeeRepository extends JpaRepository<StudentFee, Integer> {
    List<StudentFee> findAllByOrganization_Id(Integer organizationId);
}
