package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/** Stable teacher, class, and subject assignment response fields. */
public record TeacherStandardSubjectResponseDto(
    Integer id,
    @JsonProperty("user_id") Integer userId,
    @JsonProperty("organization_id") Integer organizationId,
    String type,
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("subject_id") Integer subjectId,
    @JsonProperty("academic_year_id") Integer academicYearId,
    @JsonProperty("class_teacher") boolean classTeacher,
    @JsonInclude(JsonInclude.Include.NON_NULL) @JsonProperty("teacher_name") String teacherName,
    @JsonInclude(JsonInclude.Include.NON_NULL) @JsonProperty("teacher_email") String teacherEmail,
    @JsonInclude(JsonInclude.Include.NON_NULL) @JsonProperty("created_at") Instant createdAt,
    @JsonInclude(JsonInclude.Include.NON_NULL) @JsonProperty("updated_at") Instant updatedAt,
    @JsonInclude(JsonInclude.Include.NON_NULL) @JsonProperty("Standard") Standard standard,
    @JsonInclude(JsonInclude.Include.NON_NULL) @JsonProperty("Subject") Subject subject) {

  public boolean isClassTeacher() {
    return classTeacher;
  }

  public String getTeacherName() {
    return teacherName;
  }

  public String getTeacherEmail() {
    return teacherEmail;
  }

  public record Standard(
      Integer id,
      @JsonProperty("class_name") String className,
      String section,
      String stream,
      @JsonProperty("room_name") String roomName) {}

  public record Subject(
      Integer id,
      String name,
      String code,
      @JsonProperty("is_elective") boolean elective) {}
}
