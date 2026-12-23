package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTestQuestion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OnlineTestQuestionRepository extends JpaRepository<OnlineTestQuestion, Integer> {
  List<OnlineTestQuestion> findAllByTestIdOrderByOrderIndex(Integer testId);

  List<OnlineTestQuestion> findAllByTestIdIn(List<Integer> testIds);

  @Query("select q.testId, count(q.id) from OnlineTestQuestion q where q.testId in :testIds group by q.testId")
  List<Object[]> countByTestIds(@Param("testIds") List<Integer> testIds);
}
