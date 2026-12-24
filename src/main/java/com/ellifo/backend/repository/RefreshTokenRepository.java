package com.ellifo.backend.repository;

import com.ellifo.backend.entity.RefreshToken;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Integer> {
  Optional<RefreshToken> findByTokenAndRevokedFalse(String token);
  long deleteAllByUser_Id(Integer userId);
}
