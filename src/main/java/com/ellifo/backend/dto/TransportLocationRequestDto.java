package com.ellifo.backend.dto;

import lombok.Data;

@Data
public class TransportLocationRequestDto {
  private java.math.BigDecimal latitude;
  private java.math.BigDecimal longitude;
  private Float speed;
  private Float heading;
  private Float accuracy;
}
