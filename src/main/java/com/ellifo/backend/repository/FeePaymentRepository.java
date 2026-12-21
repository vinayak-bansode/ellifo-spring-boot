package com.ellifo.backend.repository;

import com.ellifo.backend.entity.FeePayment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FeePaymentRepository extends JpaRepository<FeePayment, Integer> {
    List<FeePayment> findAllByOrganization_Id(Integer organizationId);
    java.util.Optional<FeePayment> findByIdAndOrganization_Id(Integer id,Integer organizationId);
}
