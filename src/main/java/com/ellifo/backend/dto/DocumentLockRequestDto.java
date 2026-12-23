package com.ellifo.backend.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
public record DocumentLockRequestDto(Integer id,List<Integer> ids,String bulkRequestId,
    @JsonProperty("is_locked") Boolean locked) {
  public Map<String,Object> toMap(){var m=new java.util.LinkedHashMap<String,Object>();m.put("id",id);m.put("ids",ids);m.put("bulkRequestId",bulkRequestId);m.put("is_locked",locked);return m;}
}
