package com.ellifo.backend.dto;
import java.util.List;
import java.util.Map;
public record CombinedDocumentDownloadRequestDto(String templateType,Integer templateId,Integer standardId,List<Integer> studentIds) {
  public Map<String,Object> toMap(){var m=new java.util.LinkedHashMap<String,Object>();m.put("templateType",templateType);m.put("templateId",templateId);m.put("standardId",standardId);m.put("studentIds",studentIds);return m;}
}
