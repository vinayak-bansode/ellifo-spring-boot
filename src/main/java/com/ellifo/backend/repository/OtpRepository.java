package com.ellifo.backend.repository;

import com.ellifo.backend.entity.Otp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface OtpRepository extends JpaRepository<Otp, Integer> {
    Optional<Otp> findFirstByEmailIgnoreCaseAndCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
            String email, String code, String otpType, Instant now);

    Optional<Otp> findFirstByCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
            String code, String otpType, Instant now);
}
