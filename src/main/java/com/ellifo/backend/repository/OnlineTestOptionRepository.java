package com.ellifo.backend.repository;

import com.ellifo.backend.entity.OnlineTestOption;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnlineTestOptionRepository extends JpaRepository<OnlineTestOption, Integer> {
    List<OnlineTestOption> findAllByQuestionIdOrderByOrderIndex(Integer questionId);
}
