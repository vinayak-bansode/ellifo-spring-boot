package com.ellifo.backend.repository;

import com.ellifo.backend.constants.TimetableDay;
import com.ellifo.backend.entity.Timetable;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableRepository extends JpaRepository<Timetable, Integer> {
  boolean existsByOrganization_IdAndStandard_Id(Integer organizationId, Integer standardId);

  List<Timetable> findAllByOrganization_IdAndAcademicYear_Id(Integer organizationId, Integer academicYearId);

  @Query(
      "select t from Timetable t left join fetch t.organization left join fetch t.academicYear"
          + " left join fetch t.standard left join fetch t.subject left join fetch t.user"
          + " left join fetch t.overrideOf where t.organization.id=:org and"
          + " t.academicYear.id in :years")
  List<Timetable> findAllForOrganizationYears(@Param("org") Integer organizationId,
      @Param("years") java.util.Collection<Integer> academicYearIds);

  @Query(
      "select t from Timetable t left join fetch t.organization left join fetch t.academicYear"
          + " left join fetch t.standard left join fetch t.subject left join fetch t.user"
          + " left join fetch t.overrideOf where t.organization.id=:org and t.id in :ids")
  List<Timetable> findAllScopedByIds(@Param("org") Integer organizationId,
      @Param("ids") java.util.Collection<Integer> ids);

  @Query(
      "select t from Timetable t left join fetch t.overrideOf where t.organization.id=:org"
          + " and t.overrideOf.id in :weeklyIds")
  List<Timetable> findAllOverridesForWeeklyEntries(@Param("org") Integer organizationId,
      @Param("weeklyIds") java.util.Collection<Integer> weeklyIds);
  List<Timetable> findAllByOrganization_IdAndAcademicYear_IdAndUser_Id(
      Integer organizationId, Integer academicYearId, Integer userId);

  @Query(
      "select t from Timetable t left join fetch t.standard left join fetch t.subject left join"
          + " fetch t.user where t.organization.id=:org and t.academicYear.id=:year and"
          + " t.standard.id in :standards and t.active=true and (:includeCancelled=true or"
          + " t.cancelled=false) and (:kind is null or (:kind='weekly' and t.specificDate is null)"
          + " or (:kind='dated' and t.specificDate is not null)) and (:fromDate is null or"
          + " t.specificDate is null or t.specificDate>=:fromDate) and (:toDate is null or"
          + " t.specificDate is null or t.specificDate<=:toDate) and (:date is null or"
          + " t.specificDate=:date or (t.specificDate is null and t.dayOfWeek=:day))"
          + " order by t.startTime")
  List<Timetable> findForStandards(
      @Param("org") Integer organizationId,
      @Param("year") Integer yearId,
      @Param("standards") List<Integer> standardIds,
      @Param("date") LocalDate date,
      @Param("day") TimetableDay day,
      @Param("kind") String kind,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate,
      @Param("includeCancelled") boolean includeCancelled);

  @Query(
      "select t from Timetable t left join fetch t.standard left join fetch t.subject left join"
          + " fetch t.user where t.organization.id=:org and t.academicYear.id=:year and t.user.id"
          + " in :users and (:standardsEmpty=true or t.standard.id in :standards) and t.active=true"
          + " and (:includeCancelled=true or t.cancelled=false) and (:kind is null or"
          + " (:kind='weekly' and t.specificDate is null) or (:kind='dated' and t.specificDate is"
          + " not null)) and (:fromDate is null or t.specificDate is null or"
          + " t.specificDate>=:fromDate) and (:toDate is null or t.specificDate is null or"
          + " t.specificDate<=:toDate) and (:date is null or t.specificDate=:date or"
          + " (t.specificDate is null and t.dayOfWeek=:day)) order by t.startTime")
  List<Timetable> findForTeachers(
      @Param("org") Integer organizationId,
      @Param("year") Integer yearId,
      @Param("users") List<Integer> userIds,
      @Param("standardsEmpty") boolean standardsEmpty,
      @Param("standards") List<Integer> standardIds,
      @Param("date") LocalDate date,
      @Param("day") TimetableDay day,
      @Param("kind") String kind,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate,
      @Param("includeCancelled") boolean includeCancelled);

  @Query(
      "select t from Timetable t left join fetch t.standard left join fetch t.subject left join"
          + " fetch t.user where t.id=:id and t.organization.id=:org")
  Optional<Timetable> findScoped(@Param("id") Integer id, @Param("org") Integer organizationId);

  @Query(
      "select t from Timetable t where t.organization.id=:org and t.overrideOf.id=:weekly and"
          + " t.overrideDate=:date")
  Optional<Timetable> findOverride(
      @Param("org") Integer org, @Param("weekly") Integer weeklyId, @Param("date") LocalDate date);

  @Query(
      "select t.overrideOf.id from Timetable t where t.organization.id=:org and"
          + " t.overrideDate=:date and t.overrideOf is not null")
  List<Integer> findReplacedWeeklyIds(@Param("org") Integer org, @Param("date") LocalDate date);

  @Query(
      "select t from Timetable t where t.organization.id=:org and t.academicYear.id=:year and"
          + " t.standard.id=:standard and t.active=true and ((t.specificDate=:date) or"
          + " (t.specificDate is null and :date is null)) and t.dayOfWeek=:day and t.id<>:ignore"
          + " and t.cancelled=false and t.startTime<:end and t.endTime>:start")
  List<Timetable> findConflicts(
      @Param("org") Integer org,
      @Param("year") Integer year,
      @Param("standard") Integer standard,
      @Param("date") LocalDate date,
      @Param("day") TimetableDay day,
      @Param("start") java.time.LocalTime start,
      @Param("end") java.time.LocalTime end,
      @Param("ignore") Integer ignoreId);

  @Query(
      "select t from Timetable t where t.organization.id=:org and t.academicYear.id=:year and"
          + " t.active=true and t.cancelled=false and t.id<>:ignore and ((:date is not null and"
          + " (t.specificDate=:date or (t.specificDate is null and t.dayOfWeek=:day))) or (:date is"
          + " null and ((t.specificDate is null and t.dayOfWeek=:day) or (t.specificDate>=:today"
          + " and t.dayOfWeek=:day))))")
  List<Timetable> findScheduleCandidates(
      @Param("org") Integer org,
      @Param("year") Integer year,
      @Param("date") LocalDate date,
      @Param("today") LocalDate today,
      @Param("day") TimetableDay day,
      @Param("ignore") Integer ignoreId);

  List<Timetable> findAllByOrganization_IdAndAcademicYear_IdAndSpecificDateBetween(
      Integer organizationId, Integer academicYearId, LocalDate fromDate, LocalDate toDate);
}
