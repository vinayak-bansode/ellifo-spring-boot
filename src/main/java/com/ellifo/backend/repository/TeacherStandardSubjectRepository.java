package com.ellifo.backend.repository;

import com.ellifo.backend.entity.TeacherStandardSubject;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TeacherStandardSubjectRepository
    extends JpaRepository<TeacherStandardSubject, Integer> {
  @Query(
      "select a from TeacherStandardSubject a left join fetch a.user left join fetch a.organization"
          + " left join fetch a.standard left join fetch a.subject left join fetch a.academicYear"
          + " where a.id=:id and a.organization.id=:org")
  java.util.Optional<TeacherStandardSubject> findScoped(
      @Param("id") Integer id, @Param("org") Integer organizationId);

  @Query(
      "select a from TeacherStandardSubject a left join fetch a.user left join fetch a.organization"
          + " left join fetch a.standard left join fetch a.subject left join fetch a.academicYear"
          + " where a.user.id=:userId and a.organization.id=:org")
  List<TeacherStandardSubject> findForUser(
      @Param("userId") Integer userId, @Param("org") Integer organizationId);

  @Query(
      "select a from TeacherStandardSubject a "
          + "left join fetch a.user "
          + "left join fetch a.organization "
          + "left join fetch a.standard "
          + "left join fetch a.subject "
          + "left join fetch a.academicYear "
          + "where a.organization.id = :organizationId")
  List<TeacherStandardSubject> findAllByOrganization_Id(
      @Param("organizationId") Integer organizationId);

  boolean existsByOrganization_IdAndUser_IdAndStandard_IdAndClassTeacherTrue(
      Integer organizationId, Integer userId, Integer standardId);

  @Transactional
  long deleteAllByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

  @Transactional
  long deleteAllByOrganization_IdAndSubject_IdIn(Integer organizationId, List<Integer> subjectIds);
}
