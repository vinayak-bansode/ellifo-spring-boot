package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class SyllabusRequestDto {
  @NotNull(groups = MappingCreate.class) @Positive(groups = MappingCreate.class)
  @JsonProperty("syllabus_id") private Integer syllabusId;
  @Positive(groups = CourseCreate.class)
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @NotNull(groups = CourseCreate.class) @Positive(groups = CourseCreate.class)
  @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("subject_id") private Integer subjectId;
  @NotBlank(groups = CourseCreate.class) @JsonProperty("course_name") private String courseName;
  @NotBlank(groups = RenameCourse.class) @JsonProperty("from") private String fromCourseName;
  @NotBlank(groups = RenameCourse.class) @JsonProperty("to") private String toCourseName;
  @NotNull(groups = CarryForward.class) @Positive(groups = CarryForward.class)
  @JsonProperty("source_academic_year_id") private Integer sourceAcademicYearId;
  @NotNull(groups = CarryForward.class) @Positive(groups = CarryForward.class)
  @JsonProperty("target_academic_year_id") private Integer targetAcademicYearId;
  @JsonProperty("mapping_ids") private List<Integer> mappingIds;
  @JsonProperty("carry_customizations") private Boolean carryCustomizations;
  @NotBlank(groups = {SyllabusCreate.class, ItemCreate.class}) @JsonProperty("title") private String title;
  @JsonProperty("board") private String board;
  @JsonProperty("class_name") private String className;
  @JsonProperty("subject_name") private String subjectName;
  @JsonProperty("stream") private String stream;
  @JsonProperty("language") private String language;
  @JsonProperty("description") private String description;
  @JsonProperty("learning_objectives") private String learningObjectives;
  @JsonProperty("status") private String status;
  @JsonProperty("concurrency_stamp") private Integer concurrencyStamp;
  @JsonProperty("notes") private String notes;
  @Valid @NotEmpty(groups = MappingCreate.class) @JsonProperty("assignments") private List<MappingAssignment> assignments;
  @NotEmpty(groups = Reorder.class) @JsonProperty("ordered_ids") private List<@Positive Integer> orderedIds;
  @JsonProperty("parent_id") private Integer parentId;
  @JsonProperty("sort_order") private Integer sortOrder;
  @NotNull(groups = Lock.class) @Positive(groups = Lock.class) @JsonProperty("mapping_id") private Integer mappingId;
  @JsonProperty("locked") private Boolean locked;
  @JsonProperty("item_type") private String itemType;
  @JsonProperty("learning_outcomes") private String learningOutcomes;
  @JsonProperty("estimated_minutes") private Integer estimatedMinutes;
  @NotNull(groups = BlockCreate.class) @Positive(groups = BlockCreate.class) @JsonProperty("item_id") private Integer itemId;
  @JsonProperty("block_type") private String blockType;
  @JsonProperty("purpose") private String purpose;
  @JsonProperty("body_html") private String bodyHtml;
  @JsonProperty("url") private String url;

  @Data
  public static class MappingAssignment {
    @NotNull(groups = MappingCreate.class) @Positive(groups = MappingCreate.class)
    @JsonProperty("standard_id") private Integer standardId;
    @NotNull(groups = MappingCreate.class) @Positive(groups = MappingCreate.class)
    @JsonProperty("subject_id") private Integer subjectId;
  }

  public interface MappingCreate {}
  public interface CourseCreate {}
  public interface CarryForward {}
  public interface SyllabusCreate {}
  public interface ItemCreate {}
  public interface Reorder {}
  public interface Lock {}
  public interface BlockCreate {}
  public interface RenameCourse {}
}
