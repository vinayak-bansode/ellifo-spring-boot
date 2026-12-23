package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

@Data
public class TransportPointRequestDto {
  private Double latitude;
  private Double longitude;
  @JsonAlias("latitude") private Double lat;
  @JsonAlias("longitude") private Double lng;
}
