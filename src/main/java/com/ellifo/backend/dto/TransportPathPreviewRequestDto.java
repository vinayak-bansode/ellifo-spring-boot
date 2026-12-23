package com.ellifo.backend.dto;

import java.util.List;
import lombok.Data;

@Data
public class TransportPathPreviewRequestDto {
  private List<TransportPointRequestDto> points;
}
