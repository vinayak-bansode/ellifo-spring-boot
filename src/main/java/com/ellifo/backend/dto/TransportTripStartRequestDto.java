package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class TransportTripStartRequestDto {
  @JsonProperty("route_id") private Integer routeId;
  @JsonProperty("trip_type") private String tripType;
}
