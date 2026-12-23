package com.ellifo.backend.repository;

import com.ellifo.backend.entity.FeePayment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeePaymentRepository extends JpaRepository<FeePayment, Integer> {
  List<FeePayment> findAllByOrganization_Id(Integer organizationId);

  List<FeePayment> findAllByOrganization_IdAndStudentFee_Id(Integer organizationId, Integer studentFeeId);

  List<FeePayment> findAllByOrganization_IdAndStudentFee_Student_Id(Integer organizationId, Integer studentId);

  java.util.Optional<FeePayment> findByIdAndOrganization_Id(Integer id, Integer organizationId);
}
