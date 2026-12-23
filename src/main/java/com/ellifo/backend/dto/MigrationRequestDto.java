package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class MigrationRequestDto {
  @NotNull(groups = {YearPair.class, StandardPair.class}) @Positive(groups = {YearPair.class, StandardPair.class})
  @JsonProperty("source_academic_year_id") private Integer sourceAcademicYearId;
  @NotNull(groups = {YearPair.class, StandardPair.class}) @Positive(groups = {YearPair.class, StandardPair.class})
  @JsonProperty("target_academic_year_id") private Integer targetAcademicYearId;
  @NotNull(groups = StandardPair.class) @Positive(groups = StandardPair.class)
  @JsonProperty("source_standard_id") private Integer sourceStandardId;
  @NotNull(groups = StandardPair.class) @Positive(groups = StandardPair.class)
  @JsonProperty("target_standard_id") private Integer targetStandardId;
  @NotEmpty(groups = StudentSelection.class) @JsonProperty("student_ids") private List<@Positive Integer> studentIds;
  @JsonProperty("retain_student_ids") private List<Integer> retainStudentIds;
  @JsonProperty("exclude_student_ids") private List<Integer> excludeStudentIds;
  @JsonProperty("subject_ids") private List<Integer> subjectIds;
  @JsonProperty("remove_subject_ids") private List<Integer> removeSubjectIds;
  @JsonProperty("standard_ids") private List<Integer> standardIds;
  @JsonProperty("teacher_ids") private List<Integer> teacherIds;
  private MigrationIncludeDto include;
  @Valid @NotEmpty(groups = PromotionUpdate.class) private List<PromotionRuleRequestDto> rules;

  @Data
  public static class MigrationIncludeDto {
    private Boolean subjects;
    private Boolean skills;
    @JsonProperty("teacher_assignments") private Boolean teacherAssignments;
  }

  @Data
  public static class PromotionRuleRequestDto {
    @NotNull(groups = PromotionUpdate.class) @Positive(groups = PromotionUpdate.class)
    @JsonProperty("standard_id") private Integer standardId;
    @JsonProperty("next_standard_id") private Integer nextStandardId;
  }

  public interface YearPair {}
  public interface StandardPair {}
  public interface StudentSelection {}
  public interface PromotionUpdate {}
}
