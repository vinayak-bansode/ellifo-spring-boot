package com.ellifo.backend.repository;

import com.ellifo.backend.entity.HomeworkSubmission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HomeworkSubmissionRepository extends JpaRepository<HomeworkSubmission, Integer> {
  List<HomeworkSubmission> findAllByHomeworkId(Integer homeworkId);

  List<HomeworkSubmission> findAllByHomeworkIdIn(List<Integer> homeworkIds);

  Optional<HomeworkSubmission> findByHomeworkIdAndStudentId(Integer homeworkId, Integer studentId);

  long countByHomeworkId(Integer homeworkId);

  @Query("select s.homeworkId, count(s.id) from HomeworkSubmission s "
      + "where s.homeworkId in :homeworkIds group by s.homeworkId")
  List<Object[]> countByHomeworkIds(@Param("homeworkIds") List<Integer> homeworkIds);
}
