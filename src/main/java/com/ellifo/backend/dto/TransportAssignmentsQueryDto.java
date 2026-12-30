package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class TransportAssignmentsQueryDto {
  private String search;
  private Integer page = 1;
  private Integer limit = 50;
  @BindParam("route_id") private Integer routeId;
  @BindParam("stop_id") private Integer stopId;
  // Spring's mutable model binding uses property names, not @BindParam aliases.
  public void setRoute_id(Integer value) { this.routeId = value; }
  public void setStop_id(Integer value) { this.stopId = value; }
}
