package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * Known PDF request fields are typed; school-specific template fields are
 * retained as extensions.
 */
@Getter
@Setter
public class PdfTemplateRequestDto {

  private Integer templateId;

  @JsonAlias("student_id")
  private Integer studentId;

  @JsonAlias({"standard_id", "classId", "class_id"})
  private Integer standardId;

  private String templateType;

  @JsonAlias("template_name")
  private String templateName;

  private String filename;

  private String bulkRequestId;

  private Map<String, Object> config = new LinkedHashMap<>();

  private Map<String, Object> data = new LinkedHashMap<>();

  private final Map<String, Object> extensions = new LinkedHashMap<>();

  public void setConfig(Map<String, Object> v) {
    config = v == null ? new LinkedHashMap<>() : new LinkedHashMap<>(v);
  }

  @JsonAnySetter
  public void extension(String key, Object value) {
    extensions.put(key, value);
  }

}
