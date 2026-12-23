package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTestOption;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OnlineTestOptionRepository extends JpaRepository<OnlineTestOption, Integer> {
  List<OnlineTestOption> findAllByQuestionIdOrderByOrderIndex(Integer questionId);

  List<OnlineTestOption> findAllByQuestionIdIn(List<Integer> questionIds);

  @Modifying
  @Query("delete from OnlineTestOption o where o.questionId in :questionIds")
  int deleteAllByQuestionIdIn(@Param("questionIds") List<Integer> questionIds);
}
