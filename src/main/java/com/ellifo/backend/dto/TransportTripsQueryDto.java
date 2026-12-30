package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Data
public class TransportTripsQueryDto {
  @NotNull @Min(1) private Integer page = 1;
  @NotNull @Min(1) @Max(100) private Integer limit = 20;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate date;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate from;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate to;
  private String status;
  @BindParam("route_id") private Integer routeId;
  @BindParam("trip_type") private String tripType;
  public void setRoute_id(Integer value) { this.routeId = value; }
  public void setTrip_type(String value) { this.tripType = value; }
}
