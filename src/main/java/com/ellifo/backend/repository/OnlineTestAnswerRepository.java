package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTestAnswer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnlineTestAnswerRepository extends JpaRepository<OnlineTestAnswer, Integer> {
  List<OnlineTestAnswer> findAllByAttemptId(Integer attemptId);

  List<OnlineTestAnswer> findAllByAttemptIdIn(List<Integer> attemptIds);
}
