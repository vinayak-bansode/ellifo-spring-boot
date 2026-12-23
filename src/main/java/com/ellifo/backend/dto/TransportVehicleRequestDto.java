package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class TransportVehicleRequestDto {
  @JsonProperty("vehicle_number") private String vehicleNumber;
  private String name;
  @JsonProperty("vehicle_type") private String vehicleType;
  private Integer capacity;
  @JsonProperty("driver_id") private Integer driverId;
  @JsonProperty("helper_name") private String helperName;
  @JsonProperty("helper_phone") private String helperPhone;
  @JsonProperty("is_active") private Boolean active;
}
