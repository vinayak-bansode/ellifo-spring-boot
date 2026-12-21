package com.ellifo.backend.repository;

import com.ellifo.backend.entity.ExamResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExamResultRepository extends JpaRepository<ExamResult, Integer> {
    List<ExamResult> findAllByExamId(Integer examId);

    Optional<ExamResult> findByIdAndExamId(Integer id, Integer examId);

    List<ExamResult> findAllByExamIdIn(List<Integer> examIds);

    @Query("""
            select r from ExamResult r
            join Exam e on e.id = r.examId
            where r.examId in :examIds
              and e.organizationId = :organizationId
              and e.academicYearId = :academicYearId
              and r.studentId = :studentId
            """)
    List<ExamResult> findAllForStudent(
            @Param("examIds") List<Integer> examIds,
            @Param("organizationId") Integer organizationId,
            @Param("academicYearId") Integer academicYearId,
            @Param("studentId") Integer studentId
    );

    @Query("""
            select coalesce(sum(r.marks), 0) from ExamResult r
            join Exam e on e.id = r.examId
            where r.examId in :examIds
              and e.organizationId = :organizationId
              and e.academicYearId = :academicYearId
              and r.studentId = :studentId
            """)
    BigDecimal totalForStudent(
            @Param("examIds") List<Integer> examIds,
            @Param("organizationId") Integer organizationId,
            @Param("academicYearId") Integer academicYearId,
            @Param("studentId") Integer studentId
    );

    @Query("""
            select count(distinct r.studentId) from ExamResult r
            join Exam e on e.id = r.examId
            where r.examId in :examIds
              and e.organizationId = :organizationId
              and e.academicYearId = :academicYearId
            """)
    long countStudents(
            @Param("examIds") List<Integer> examIds,
            @Param("organizationId") Integer organizationId,
            @Param("academicYearId") Integer academicYearId
    );

    @Query("""
            select count(distinct r.studentId) from ExamResult r
            join Exam e on e.id = r.examId
            where r.examId in :examIds
              and e.organizationId = :organizationId
              and e.academicYearId = :academicYearId
              and r.marks > :marks
            """)
    long countScoringMore(
            @Param("examIds") List<Integer> examIds,
            @Param("organizationId") Integer organizationId,
            @Param("academicYearId") Integer academicYearId,
            @Param("marks") BigDecimal marks
    );

    @Query("""
            select count(distinct r.studentId) from ExamResult r
            join Exam e on e.id = r.examId
            where r.examId in :examIds
              and e.organizationId = :organizationId
              and e.academicYearId = :academicYearId
              and r.marks < :marks
            """)
    long countScoringLess(
            @Param("examIds") List<Integer> examIds,
            @Param("organizationId") Integer organizationId,
            @Param("academicYearId") Integer academicYearId,
            @Param("marks") BigDecimal marks
    );
}
