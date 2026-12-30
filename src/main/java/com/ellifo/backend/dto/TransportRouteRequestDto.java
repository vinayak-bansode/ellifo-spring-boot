package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;

@Data
public class TransportRouteRequestDto {
  private String name;
  private String code;
  private String description;
  @JsonProperty("vehicle_id") private Integer vehicleId;
  @JsonProperty("driver_id") private Integer driverId;
  @JsonProperty("is_active") private Boolean active;
  private List<TransportRouteStopRequestDto> stops;
  @JsonProperty("path_geometry") private List<List<Double>> pathGeometry;
  @JsonProperty("distance_m") private Integer distanceMeters;
  @JsonProperty("duration_s") private Integer durationSeconds;
}
