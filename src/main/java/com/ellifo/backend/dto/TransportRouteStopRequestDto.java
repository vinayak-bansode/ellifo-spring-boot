package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class TransportRouteStopRequestDto {
  private Integer id;
  private String name;
  private String landmark;
  private BigDecimal latitude;
  private BigDecimal longitude;
  private Integer sequence;
  @JsonProperty("is_school") private Boolean school;
  @JsonProperty("pickup_time") private String pickupTime;
  @JsonProperty("drop_time") private String dropTime;
  @JsonProperty("radius_m") private Integer radiusMeters;
}
