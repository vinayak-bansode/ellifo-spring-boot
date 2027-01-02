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
          + " left join fetch a.standard left join fetch a.subject linkedSubject left join fetch a.academicYear"
          + " where a.user.id=:userId and a.organization.id=:org"
          + " and (a.subject is null or linkedSubject.id is not null)")
  List<TeacherStandardSubject> findForUser(
      @Param("userId") Integer userId, @Param("org") Integer organizationId);

  @Query(
      "select a from TeacherStandardSubject a "
          + "left join fetch a.user "
          + "left join fetch a.organization "
          + "left join fetch a.standard "
          + "left join fetch a.subject linkedSubject "
          + "left join fetch a.academicYear "
          + "where a.organization.id = :organizationId "
          + "and (a.subject is null or linkedSubject.id is not null)")
  List<TeacherStandardSubject> findAllByOrganization_Id(
      @Param("organizationId") Integer organizationId);

  @Query(
      "select a from TeacherStandardSubject a "
          + "left join fetch a.user "
          + "left join fetch a.organization "
          + "left join fetch a.standard "
          + "left join fetch a.subject linkedSubject "
          + "left join fetch a.academicYear "
          + "where a.organization.id = :organizationId and a.academicYear.id = :academicYearId "
          + "and (a.subject is null or linkedSubject.id is not null)")
  List<TeacherStandardSubject> findAllByOrganization_IdAndAcademicYear_Id(
      @Param("organizationId") Integer organizationId,
      @Param("academicYearId") Integer academicYearId);

  @Query(
      "select a from TeacherStandardSubject a left join fetch a.user left join fetch a.organization"
          + " left join fetch a.standard left join fetch a.subject left join fetch a.academicYear"
          + " where a.organization.id=:org and a.user.id=:userId and upper(a.type)=upper(:type)"
          + " and ((:standardId is null and a.standard is null) or a.standard.id=:standardId)"
          + " and ((:subjectId is null and a.subject is null) or a.subject.id=:subjectId)"
          + " and ((:yearId is null and a.academicYear is null) or a.academicYear.id=:yearId)")
  java.util.Optional<TeacherStandardSubject> findMatchingAssignment(
      @Param("org") Integer organizationId,
      @Param("userId") Integer userId,
      @Param("type") String type,
      @Param("standardId") Integer standardId,
      @Param("subjectId") Integer subjectId,
      @Param("yearId") Integer academicYearId);

  @Query("select distinct u from TeacherStandardSubject a join a.user u"
      + " where a.organization.id=:org and u.organization.id=:org and u.active=true"
      + " and a.standard.id in :standards"
      + " and (:year is null or a.academicYear is null or a.academicYear.id=:year)"
      + " and (:subject is null or a.classTeacher=true or a.subject is null or a.subject.id=:subject)")
  List<com.ellifo.backend.entity.User> findNotificationTeachers(
      @Param("org") Integer organizationId,
      @Param("standards") List<Integer> standardIds,
      @Param("year") Integer academicYearId,
      @Param("subject") Integer subjectId);

  boolean existsByOrganization_IdAndUser_IdAndStandard_IdAndClassTeacherTrue(
      Integer organizationId, Integer userId, Integer standardId);

  @Transactional
  long deleteAllByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

  @Transactional
  long deleteAllByOrganization_IdAndSubject_IdIn(Integer organizationId, List<Integer> subjectIds);
}
