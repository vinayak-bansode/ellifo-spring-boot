package com.ellifo.backend.repository;

import com.ellifo.backend.entity.FeePayment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface FeePaymentRepository extends JpaRepository<FeePayment, Integer> {
  @EntityGraph(attributePaths = {"studentFee", "studentFee.student"})
  List<FeePayment> findAllByOrganization_Id(Integer organizationId);

  @EntityGraph(attributePaths = {"studentFee", "studentFee.student"})
  List<FeePayment> findAllByOrganization_IdAndStudentFee_Id(Integer organizationId, Integer studentFeeId);

  @EntityGraph(attributePaths = {"studentFee", "studentFee.student"})
  List<FeePayment> findAllByOrganization_IdAndStudentFee_Student_Id(Integer organizationId, Integer studentId);

  @EntityGraph(attributePaths = {"studentFee", "studentFee.student"})
  java.util.Optional<FeePayment> findByIdAndOrganization_Id(Integer id, Integer organizationId);
}
