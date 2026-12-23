package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record PermissionEntityResponseDto(
    String entity,
    List<String> permissions,
    @JsonProperty("userpermission") List<String> userPermissions) {}
