package com.ellifo.backend.dto;

import java.util.Map;

/** Client entity versions are dynamic keys because each app version can sync different entities. */
public record SyncCheckRequestDto(Map<String, Long> versions) {
  public Map<String, Object> toMap() {
    return versions == null ? Map.of() : Map.of("versions", versions);
  }
}
