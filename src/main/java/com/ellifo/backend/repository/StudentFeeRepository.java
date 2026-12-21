package com.ellifo.backend.repository;

import com.ellifo.backend.entity.StudentFee;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentFeeRepository extends JpaRepository<StudentFee, Integer> {
  List<StudentFee> findAllByOrganization_Id(Integer organizationId);

  List<StudentFee> findAllByOrganization_IdAndAcademicYear_Id(
      Integer organizationId, Integer academicYearId);

  List<StudentFee> findAllByOrganization_IdAndStudent_Id(Integer organizationId, Integer studentId);

  java.util.Optional<StudentFee> findByIdAndOrganization_Id(Integer id, Integer organizationId);
}
