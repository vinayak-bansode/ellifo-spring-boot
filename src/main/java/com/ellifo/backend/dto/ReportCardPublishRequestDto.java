package com.ellifo.backend.dto;
import java.util.Map;
public record ReportCardPublishRequestDto(Integer templateId,Integer standardId,Integer studentId,Boolean published) {
  public Map<String,Object> toMap(){var m=new java.util.LinkedHashMap<String,Object>();m.put("templateId",templateId);m.put("standardId",standardId);m.put("studentId",studentId);m.put("published",published);return m;}
}
