package com.ellifo.backend.repository;

import com.ellifo.backend.entity.HomeworkSubmission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HomeworkSubmissionRepository extends JpaRepository<HomeworkSubmission, Integer> {
  List<HomeworkSubmission> findAllByHomeworkId(Integer homeworkId);

  List<HomeworkSubmission> findAllByHomeworkIdIn(List<Integer> homeworkIds);

  Optional<HomeworkSubmission> findByHomeworkIdAndStudentId(Integer homeworkId, Integer studentId);

  long countByHomeworkId(Integer homeworkId);
}
