package com.ellifo.backend.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class StandardRequestDto {
  @NotBlank private String class_name;
  private String section;
  private String stream;
  private String room_name;
}
