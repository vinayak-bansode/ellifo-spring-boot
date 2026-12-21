package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TeacherLeave;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TeacherLeaveRepository extends JpaRepository<TeacherLeave, Integer>,
        JpaSpecificationExecutor<TeacherLeave> {
    Optional<TeacherLeave> findByIdAndOrganization_Id(Integer id, Integer organizationId);

    List<TeacherLeave> findAllByOrganization_IdAndTeacher_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Integer organizationId, Integer teacherId, Collection<String> statuses,
            LocalDate latestStartDate, LocalDate earliestEndDate);
}
