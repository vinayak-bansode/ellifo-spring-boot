package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTestQuestion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnlineTestQuestionRepository extends JpaRepository<OnlineTestQuestion, Integer> {
    List<OnlineTestQuestion> findAllByTestIdOrderByOrderIndex(Integer testId);
}
