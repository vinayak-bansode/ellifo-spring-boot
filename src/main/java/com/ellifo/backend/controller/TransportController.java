package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TransportAssignmentsQueryDto;
import com.ellifo.backend.dto.TransportTripsQueryDto;
import com.ellifo.backend.dto.TransportPathPreviewRequestDto;
import com.ellifo.backend.dto.TransportVehicleRequestDto;
import com.ellifo.backend.dto.TransportRouteRequestDto;
import com.ellifo.backend.dto.TransportAssignmentRequestDto;
import com.ellifo.backend.dto.TransportTripStartRequestDto;
import com.ellifo.backend.dto.TransportLocationRequestDto;
import com.ellifo.backend.dto.TransportStudentTripRequestDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.TransportManagementService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/transport")
@RequiredArgsConstructor
public class TransportController {
  private final TransportManagementService service;

  @GetMapping("/my-transport")
  public ApiResponseDto<?> family(
      @RequestParam(name = "path", defaultValue = "true") boolean withPath) {
    return service.family(withPath);
  }

  @GetMapping("/driver/today")
  public ApiResponseDto<?> driverToday() {
    return service.driverToday();
  }

  @GetMapping("/drivers")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> drivers() {
    return service.drivers();
  }

  @GetMapping("/geocode")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> geocode(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) Double lat,
      @RequestParam(required = false) Double lng,
      @RequestParam(required = false) String session) {
    return service.geocode(q, lat, lng, session);
  }

  @GetMapping("/place-details")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> placeDetails(
      @RequestParam(name = "place_id") String placeId,
      @RequestParam(required = false) String session) {
    return service.placeDetails(placeId, session);
  }

  @PostMapping("/routes/preview-path")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> preview(@jakarta.validation.Valid @RequestBody TransportPathPreviewRequestDto b) {
    return service.previewPath(b);
  }

  @GetMapping("/vehicles")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> vehicles(
      @RequestParam(required = false) String search,
      @RequestParam(name = "is_active", required = false) Boolean active) {
    return service.vehicles(search, active);
  }

  @PostMapping("/vehicles")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_TRANSPORT")
  public ApiResponseDto<?> addVehicle(@jakarta.validation.Valid @RequestBody TransportVehicleRequestDto b) {
    return service.saveVehicle(null, b);
  }

  @PutMapping("/vehicles/{id}")
  @RequiresPermission("EDIT_TRANSPORT")
  public ApiResponseDto<?> editVehicle(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody TransportVehicleRequestDto b) {
    return service.saveVehicle(id, b);
  }

  @DeleteMapping("/vehicles/{id}")
  @RequiresPermission("DELETE_TRANSPORT")
  public ApiResponseDto<?> deleteVehicle(@PathVariable Integer id) {
    return service.deleteVehicle(id);
  }

  @GetMapping("/routes")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> routes(
      @RequestParam(required = false) String search,
      @RequestParam(name = "is_active", required = false) Boolean active) {
    return service.routes(search, active);
  }

  @GetMapping("/routes/{id}")
  public ApiResponseDto<?> route(@PathVariable Integer id) {
    return service.route(id);
  }

  @PostMapping("/routes")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_TRANSPORT")
  public ApiResponseDto<?> addRoute(@jakarta.validation.Valid @RequestBody TransportRouteRequestDto b) {
    return service.saveRoute(null, b);
  }

  @PutMapping("/routes/{id}")
  @RequiresPermission("EDIT_TRANSPORT")
  public ApiResponseDto<?> editRoute(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody TransportRouteRequestDto b) {
    return service.saveRoute(id, b);
  }

  @DeleteMapping("/routes/{id}")
  @RequiresPermission("DELETE_TRANSPORT")
  public ApiResponseDto<?> deleteRoute(@PathVariable Integer id) {
    return service.deleteRoute(id);
  }

  @GetMapping("/students")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> students(
      @RequestParam(required = false) String search,
      @RequestParam(defaultValue = "50") int limit,
      @RequestParam(defaultValue = "false") boolean unassigned) {
    return service.searchStudents(search, limit, unassigned);
  }

  @GetMapping("/assignments")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> assignments(@jakarta.validation.Valid @ModelAttribute TransportAssignmentsQueryDto q) {
    return service.assignments(q);
  }

  @PostMapping("/assignments")
  @RequiresAnyPermission({"EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> assign(@jakarta.validation.Valid @RequestBody TransportAssignmentRequestDto b) {
    return service.assign(b);
  }

  @DeleteMapping("/assignments/{id}")
  @RequiresAnyPermission({"EDIT_TRANSPORT", "DELETE_TRANSPORT"})
  public ApiResponseDto<?> unassign(@PathVariable Integer id) {
    return service.unassign(id);
  }

  @GetMapping("/trips")
  public ApiResponseDto<?> trips(@Valid @ModelAttribute TransportTripsQueryDto q) {
    return service.trips(q);
  }

  @GetMapping("/trips/active")
  public ApiResponseDto<?> activeTrips() {
    TransportTripsQueryDto query = new TransportTripsQueryDto();
    query.setStatus("IN_PROGRESS");
    return service.trips(query);
  }

  @PostMapping("/trips/start")
  public ApiResponseDto<?> start(@jakarta.validation.Valid @RequestBody TransportTripStartRequestDto b) {
    return service.startTrip(b);
  }

  @GetMapping("/trips/{id}")
  public ApiResponseDto<?> trip(@PathVariable Integer id) {
    return service.trip(id, true);
  }

  @GetMapping("/trips/{id}/live")
  public ApiResponseDto<?> live(@PathVariable Integer id) {
    return service.trip(id, false);
  }

  @PostMapping("/trips/{id}/location")
  public ApiResponseDto<?> location(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody TransportLocationRequestDto b) {
    return service.location(id, b);
  }

  @PostMapping("/trips/{id}/stops/{stopId}/{action}")
  public ApiResponseDto<?> stop(
      @PathVariable Integer id, @PathVariable Integer stopId, @PathVariable String action) {
    return service.markStop(id, stopId, action);
  }

  @PostMapping("/trips/{id}/students/{studentId}")
  public ApiResponseDto<?> student(
      @PathVariable Integer id,
      @PathVariable Integer studentId,
      @jakarta.validation.Valid @RequestBody TransportStudentTripRequestDto b) {
    return service.markStudent(id, studentId, b);
  }

  @PostMapping("/trips/{id}/end")
  public ApiResponseDto<?> end(@PathVariable Integer id) {
    return service.end(id, false);
  }

  @PostMapping("/trips/{id}/cancel")
  public ApiResponseDto<?> cancel(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody(required = false) TransportStudentTripRequestDto b) {
    return service.end(id, true);
  }
}
