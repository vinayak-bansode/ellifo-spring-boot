package com.ellifo.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record FormConfigurationRequestDto(@NotEmpty List<FormFieldDto> fields) {
  public record FormFieldDto(
      String name,
      String label,
      String type,
      Boolean required,
      Boolean enabled,
      Integer order,
      List<String> options) {}
}
