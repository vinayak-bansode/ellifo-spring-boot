package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record DashboardResponseDto(
    String role,
    String date,
    @JsonProperty("student_count") Long studentCount,
    @JsonProperty("teacher_count") Long teacherCount,
    @JsonProperty("todays_timetable") List<Map<String, Object>> todaysTimetable,
    @JsonProperty("assigned_subjects") List<Map<String, Object>> assignedSubjects,
    List<Map<String, Object>> subjects,
    List<Map<String, Object>> children,
    @JsonProperty("todays_calendar") Map<String, Object> todaysCalendar,
    @JsonProperty("todays_birthdays") Map<String, Object> todaysBirthdays,
    @JsonProperty("tomorrows_birthdays") Map<String, Object> tomorrowsBirthdays,
    @JsonProperty("todays_exams") List<Map<String, Object>> todaysExams,
    @JsonProperty("tomorrows_exams") List<Map<String, Object>> tomorrowsExams,
    @JsonProperty("fee_stats") Map<String, Object> feeStats,
    @JsonProperty("gender_count") Map<String, Object> genderCount,
    @JsonProperty("class_distribution") List<Map<String, Object>> classDistribution,
    Map<String, Object> student,
    @JsonProperty("todays_attendance") Map<String, Object> todaysAttendance,
    @JsonProperty("enquiry_stats") Map<String, Object> enquiryStats,
    @JsonProperty("admission_stats") Map<String, Object> admissionStats,
    @JsonProperty("homework_due") Map<String, Object> homeworkDue) {}
