package com.ellifo.backend.dto;

import com.ellifo.backend.constants.LessonPlanAttachmentType;
import com.ellifo.backend.constants.LessonPlanNoteVisibility;
import com.ellifo.backend.constants.LessonPlanReferenceType;
import com.ellifo.backend.constants.LessonPlanSourceType;
import com.ellifo.backend.constants.LessonPlanVisibility;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.Data;

@Data
public class LessonPlanRequestDto {
  @JsonProperty("academic_year_id") private Integer academicYearId;
  @NotNull(groups = ValidationGroups.Create.class)
  @JsonProperty("standard_id") private Integer standardId;
  @JsonProperty("section_id") private Integer sectionId;
  @JsonProperty("subject_id") private Integer subjectId;
  @JsonProperty("teacher_id") private Integer teacherId;
  @JsonProperty("timetable_id") private Integer timetableId;
  @NotBlank(groups = ValidationGroups.Create.class) private String title;
  private String description;
  @JsonProperty("learning_objectives") private String learningObjectives;
  @JsonProperty("learning_outcomes") private String learningOutcomes;
  @NotNull(groups = ValidationGroups.Create.class)
  @JsonProperty("planned_date") private LocalDate plannedDate;
  @JsonProperty("start_time") private LocalTime startTime;
  @JsonProperty("end_time") private LocalTime endTime;
  @JsonProperty("planned_duration_minutes") private Integer plannedDurationMinutes;
  @Valid private List<LessonPlanItemRequestDto> items;
  @Valid private List<LessonPlanAttachmentRequestDto> attachments;
  @Valid private List<LessonPlanReferenceRequestDto> references;
  @Valid private List<LessonPlanNoteRequestDto> notes;

  @Data
  public static class LessonPlanItemRequestDto {
    @JsonProperty("source_type") private LessonPlanSourceType sourceType = LessonPlanSourceType.CUSTOM;
    @JsonProperty("syllabus_mapping_id") private Integer syllabusMappingId;
    @JsonProperty("syllabus_item_id") private Integer syllabusItemId;
    @JsonProperty("parent_id") private Integer parentId;
    @JsonProperty("item_type") private String itemType = "TOPIC";
    @NotBlank private String title;
    private String description;
    @JsonProperty("body_html") private String bodyHtml;
    @JsonProperty("learning_objectives") private String learningObjectives;
    @JsonProperty("learning_outcomes") private String learningOutcomes;
    @JsonProperty("planned_minutes") private Integer plannedMinutes;
    @JsonProperty("sort_order") private Integer sortOrder;
    @JsonProperty("teacher_notes") private String teacherNotes;
  }

  @Data
  public static class LessonPlanAttachmentRequestDto {
    @JsonProperty("lesson_plan_item_id") private Integer lessonPlanItemId;
    @JsonProperty("attachment_type") private LessonPlanAttachmentType attachmentType = LessonPlanAttachmentType.ATTACHMENT;
    private String purpose = "ATTACHMENT";
    private String title;
    @JsonProperty("body_html") private String bodyHtml;
    private String description;
    private String url;
    @JsonProperty("file_key") private String fileKey;
    @JsonProperty("file_name") private String fileName;
    @JsonProperty("file_type") private String fileType;
    @JsonProperty("file_size") private Integer fileSize;
    @JsonProperty("video_id") private String videoId;
    @JsonProperty("syllabus_block_id") private Integer syllabusBlockId;
    private LessonPlanVisibility visibility = LessonPlanVisibility.EVERYONE;
    @JsonProperty("sort_order") private Integer sortOrder;
  }

  @Data
  public static class LessonPlanReferenceRequestDto {
    @JsonProperty("lesson_plan_item_id") private Integer lessonPlanItemId;
    @JsonProperty("reference_type") private LessonPlanReferenceType referenceType = LessonPlanReferenceType.OTHER;
    private String title = "Reference";
    private String description;
    private String url;
    @JsonProperty("book_title") private String bookTitle;
    private String author;
    private String edition;
    @JsonProperty("chapter_or_page_range") private String chapterOrPageRange;
    @JsonProperty("syllabus_mapping_id") private Integer syllabusMappingId;
    @JsonProperty("syllabus_item_id") private Integer syllabusItemId;
    @JsonProperty("sort_order") private Integer sortOrder;
    private LessonPlanVisibility visibility = LessonPlanVisibility.EVERYONE;
  }

  @Data
  public static class LessonPlanNoteRequestDto {
    @JsonProperty("lesson_plan_item_id") private Integer lessonPlanItemId;
    @NotBlank private String content;
    private LessonPlanNoteVisibility visibility = LessonPlanNoteVisibility.TEACHER_ONLY;
  }

  @Data
  public static class LessonPlanCoverageRequestDto {
    @JsonProperty("coverage_status") private com.ellifo.backend.constants.LessonPlanCoverageStatus coverageStatus;
    @JsonProperty("covered_minutes") private Integer coveredMinutes;
    @JsonProperty("coverage_notes") private String coverageNotes;
    @JsonProperty("covered_at") private java.time.Instant coveredAt;
  }
}
