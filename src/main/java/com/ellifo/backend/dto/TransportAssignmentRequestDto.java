package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;

@Data
public class TransportAssignmentRequestDto {
  @JsonProperty("student_ids") private List<Integer> studentIds;
  @JsonProperty("student_id") private Integer studentId;
  @JsonProperty("route_id") private Integer routeId;
  @JsonProperty("stop_id") private Integer stopId;
  @JsonProperty("trip_type") private String tripType;
}
