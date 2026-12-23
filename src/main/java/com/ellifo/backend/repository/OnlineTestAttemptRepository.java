package com.ellifo.backend.repository;

import com.ellifo.backend.constants.OnlineTestAttemptStatus;
import com.ellifo.backend.entity.OnlineTestAttempt;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OnlineTestAttemptRepository extends JpaRepository<OnlineTestAttempt, Integer> {
  java.util.List<com.ellifo.backend.entity.OnlineTestAttempt> findAllByTestId(Integer testId);

  long countByTestIdAndStatus(Integer testId, OnlineTestAttemptStatus status);

  Optional<OnlineTestAttempt> findByTestIdAndStudentId(Integer testId, Integer studentId);

  Optional<OnlineTestAttempt> findByTestIdAndGuestEmailIgnoreCase(
      Integer testId, String guestEmail);

  Optional<OnlineTestAttempt> findByIdAndTestId(Integer id, Integer testId);

  java.util.List<OnlineTestAttempt> findAllByTestIdInAndStudentIdIn(
      java.util.List<Integer> testIds, java.util.List<Integer> studentIds);

  @Query("select a.testId, count(a.id) from OnlineTestAttempt a where a.testId in :testIds and a.status = :status group by a.testId")
  java.util.List<Object[]> countByTestIdsAndStatus(
      @Param("testIds") java.util.List<Integer> testIds,
      @Param("status") OnlineTestAttemptStatus status);
}
