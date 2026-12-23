package com.ellifo.backend.dto;

import java.util.Map;

public record ReportCardConfigRequestDto(Integer templateId, Integer standardId, Map<String, Object> config) {
  public Map<String, Object> toMap() {
    var m = new java.util.LinkedHashMap<String, Object>();
    m.put("templateId", templateId);
    m.put("standardId", standardId);
    m.put("config", config == null ? Map.of() : config);
    return m;
  }
}
