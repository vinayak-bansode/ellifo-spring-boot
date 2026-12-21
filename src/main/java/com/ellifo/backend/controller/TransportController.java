package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.TransportManagementService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/transport")
@RequiredArgsConstructor
public class TransportController {
  private final TransportManagementService service;

  @GetMapping("/my-transport")
  public ApiResponseDto<?> family() {
    return service.family();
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
  public ApiResponseDto<?> geocode(@RequestParam Map<String, String> q) {
    return service.geocode(q);
  }

  @GetMapping("/place-details")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> placeDetails(@RequestParam Map<String, String> q) {
    return service.placeDetails(q);
  }

  @PostMapping("/routes/preview-path")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> preview(@RequestBody Map<String, Object> b) {
    return service.previewPath(b);
  }

  @GetMapping("/vehicles")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> vehicles(@RequestParam Map<String, String> q) {
    return service.vehicles(q);
  }

  @PostMapping("/vehicles")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_TRANSPORT")
  public ApiResponseDto<?> addVehicle(@RequestBody Map<String, Object> b) {
    return service.saveVehicle(null, b);
  }

  @PutMapping("/vehicles/{id}")
  @RequiresPermission("EDIT_TRANSPORT")
  public ApiResponseDto<?> editVehicle(
      @PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.saveVehicle(id, b);
  }

  @DeleteMapping("/vehicles/{id}")
  @RequiresPermission("DELETE_TRANSPORT")
  public ApiResponseDto<?> deleteVehicle(@PathVariable Integer id) {
    return service.deleteVehicle(id);
  }

  @GetMapping("/routes")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> routes(@RequestParam Map<String, String> q) {
    return service.routes(q);
  }

  @GetMapping("/routes/{id}")
  public ApiResponseDto<?> route(@PathVariable Integer id) {
    return service.route(id);
  }

  @PostMapping("/routes")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_TRANSPORT")
  public ApiResponseDto<?> addRoute(@RequestBody Map<String, Object> b) {
    return service.saveRoute(null, b);
  }

  @PutMapping("/routes/{id}")
  @RequiresPermission("EDIT_TRANSPORT")
  public ApiResponseDto<?> editRoute(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.saveRoute(id, b);
  }

  @DeleteMapping("/routes/{id}")
  @RequiresPermission("DELETE_TRANSPORT")
  public ApiResponseDto<?> deleteRoute(@PathVariable Integer id) {
    return service.deleteRoute(id);
  }

  @GetMapping("/students")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> students(@RequestParam Map<String, String> q) {
    return service.searchStudents(q);
  }

  @GetMapping("/assignments")
  @RequiresAnyPermission({"VIEW_TRANSPORT", "EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> assignments(@RequestParam Map<String, String> q) {
    return service.assignments(q);
  }

  @PostMapping("/assignments")
  @RequiresAnyPermission({"EDIT_TRANSPORT", "ADD_TRANSPORT"})
  public ApiResponseDto<?> assign(@RequestBody Map<String, Object> b) {
    return service.assign(b);
  }

  @DeleteMapping("/assignments/{id}")
  @RequiresAnyPermission({"EDIT_TRANSPORT", "DELETE_TRANSPORT"})
  public ApiResponseDto<?> unassign(@PathVariable Integer id) {
    return service.unassign(id);
  }

  @GetMapping("/trips")
  public ApiResponseDto<?> trips(@RequestParam Map<String, String> q) {
    return service.trips(q);
  }

  @GetMapping("/trips/active")
  public ApiResponseDto<?> activeTrips() {
    return service.trips(Map.of("status", "IN_PROGRESS"));
  }

  @PostMapping("/trips/start")
  public ApiResponseDto<?> start(@RequestBody Map<String, Object> b) {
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
  public ApiResponseDto<?> location(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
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
      @RequestBody Map<String, Object> b) {
    return service.markStudent(id, studentId, b);
  }

  @PostMapping("/trips/{id}/end")
  public ApiResponseDto<?> end(@PathVariable Integer id) {
    return service.end(id, false);
  }

  @PostMapping("/trips/{id}/cancel")
  public ApiResponseDto<?> cancel(
      @PathVariable Integer id, @RequestBody(required = false) Map<String, Object> b) {
    return service.end(id, true);
  }
}
