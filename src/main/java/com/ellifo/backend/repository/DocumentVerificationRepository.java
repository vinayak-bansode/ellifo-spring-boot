package com.ellifo.backend.repository;

import com.ellifo.backend.entity.DocumentVerification;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentVerificationRepository
    extends JpaRepository<DocumentVerification, Integer> {
  Optional<DocumentVerification> findByToken(String token);
}
