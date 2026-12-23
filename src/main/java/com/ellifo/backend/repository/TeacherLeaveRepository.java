package com.ellifo.backend.repository;

import com.ellifo.backend.constants.TeacherLeaveStatus;
import com.ellifo.backend.entity.TeacherLeave;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

public interface TeacherLeaveRepository
    extends JpaRepository<TeacherLeave, Integer>, JpaSpecificationExecutor<TeacherLeave> {
  @EntityGraph(attributePaths = {"teacher", "actionBy", "organization", "academicYear"})
  Optional<TeacherLeave> findByIdAndOrganization_Id(Integer id, Integer organizationId);

  @Override
  @EntityGraph(attributePaths = {"teacher", "actionBy", "organization", "academicYear"})
  List<TeacherLeave> findAll(Specification<TeacherLeave> specification, Sort sort);

  @Override
  @EntityGraph(attributePaths = {"teacher", "actionBy", "organization", "academicYear"})
  Page<TeacherLeave> findAll(Specification<TeacherLeave> specification, Pageable pageable);

  @Override
  @EntityGraph(attributePaths = {"teacher", "actionBy", "organization", "academicYear"})
  List<TeacherLeave> findAll(Specification<TeacherLeave> specification);

  List<TeacherLeave>
      findAllByOrganization_IdAndTeacher_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
          Integer organizationId,
          Integer teacherId,
          Collection<TeacherLeaveStatus> statuses,
          LocalDate latestStartDate,
          LocalDate earliestEndDate);
}
