package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTestAttempt;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnlineTestAttemptRepository extends JpaRepository<OnlineTestAttempt, Integer> {
  java.util.List<com.ellifo.backend.entity.OnlineTestAttempt> findAllByTestId(Integer testId);

  long countByTestIdAndStatus(Integer testId, String status);

  Optional<OnlineTestAttempt> findByTestIdAndStudentId(Integer testId, Integer studentId);

  Optional<OnlineTestAttempt> findByTestIdAndGuestEmailIgnoreCase(
      Integer testId, String guestEmail);

  Optional<OnlineTestAttempt> findByIdAndTestId(Integer id, Integer testId);
}
