package com.ellifo.backend.dto;
import java.util.List;
import java.util.Map;
public record BulkDocumentDeleteRequestDto(List<Integer> ids) { public Map<String,Object> toMap(){return Map.of("ids",ids==null?List.of():ids);} }
