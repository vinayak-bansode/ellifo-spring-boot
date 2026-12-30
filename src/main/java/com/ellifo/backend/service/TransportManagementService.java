package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TransportAssignmentsQueryDto;
import com.ellifo.backend.dto.TransportTripsQueryDto;
import com.ellifo.backend.dto.TransportPathPreviewRequestDto;
import com.ellifo.backend.dto.TransportVehicleRequestDto;
import com.ellifo.backend.dto.TransportRouteRequestDto;
import com.ellifo.backend.dto.TransportRouteStopRequestDto;
import com.ellifo.backend.dto.TransportAssignmentRequestDto;
import com.ellifo.backend.dto.TransportTripStartRequestDto;
import com.ellifo.backend.dto.TransportLocationRequestDto;
import com.ellifo.backend.dto.TransportStudentTripRequestDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.PermissionEvaluator;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Service
@RequiredArgsConstructor
public class TransportManagementService {
  private final CurrentUserService current;
  private final UserRepository users;
  private final StudentRepository students;
  private final VehicleRepository vehicles;
  private final TransportRouteRepository routes;
  private final RouteStopRepository routeStops;
  private final StudentTransportRepository assignments;
  private final TransportTripRepository trips;
  private final TripStopRepository tripStops;
  private final TripStudentRepository tripStudents;
  private final TripLocationRepository locations;
  private final PermissionEvaluator permissionEvaluator;

  @Value("${app.transport.google-maps-api-key:}")
  private String mapsApiKey;

  public ApiResponseDto<?> geocode(String q, Double lat, Double lng, String session) {
    String text = Objects.requireNonNullElse(q, "").trim();
    if (text.length() < 3) return ApiResponseDto.success(List.of());
    if (mapsApiKey != null && !mapsApiKey.isBlank()) {
      try {
        Map<String, Object> request = new java.util.LinkedHashMap<>();
        request.put("input", text);
        request.put("languageCode", "en");
        if (session != null && !session.isBlank()) request.put("sessionToken", session);
        if (validPlaceCoordinates(lat, lng))
          request.put("locationBias", Map.of("circle", Map.of(
              "center", Map.of("latitude", lat, "longitude", lng), "radius", 50000)));
        Map<?, ?> response = RestClient.create()
            .post()
            .uri("https://places.googleapis.com/v1/places:autocomplete")
            .header("X-Goog-Api-Key", mapsApiKey)
            .header("X-Goog-FieldMask",
                "suggestions.placePrediction.placeId,suggestions.placePrediction.text,suggestions.placePrediction.structuredFormat")
            .body(request)
            .retrieve()
            .body(Map.class);
        return ApiResponseDto.success(TransportPlaceMapper.googleAutocomplete(response, text));
      } catch (Exception ignored) {
        // The Node implementation falls back to OpenStreetMap when Google search fails.
      }
    }
    UriComponentsBuilder builder = UriComponentsBuilder
        .fromUriString("https://nominatim.openstreetmap.org/search")
        .queryParam("format", "jsonv2")
        .queryParam("limit", 8)
        .queryParam("q", text);
    if (validPlaceCoordinates(lat, lng))
      builder.queryParam("viewbox", (lng - 0.5) + "," + (lat + 0.5) + "," + (lng + 0.5) + "," + (lat - 0.5));
    String uri = builder.build().encode().toUriString();
    try {
      List<Map<String, Object>> raw = RestClient.create()
          .get().uri(uri).header("User-Agent", "Ellifo-School-ERP/1.0")
          .retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() {});
      return ApiResponseDto.success(TransportPlaceMapper.nominatim(raw));
    } catch (Exception ignored) {
      // Node returns an empty result after its provider fallbacks are exhausted.
      return ApiResponseDto.success(List.of());
    }
  }

  public ApiResponseDto<?> placeDetails(String placeId, String session) {
    if (placeId == null || !placeId.matches("[A-Za-z0-9_-]+"))
      throw new IllegalArgumentException("place_id is required");
    if (mapsApiKey == null || mapsApiKey.isBlank())
      throw new IllegalArgumentException("Place details need Google Maps on the server");
    UriComponentsBuilder builder = UriComponentsBuilder
        .fromUriString("https://places.googleapis.com/v1/places/" + placeId)
        .queryParam("languageCode", "en");
    if (session != null && !session.isBlank()) builder.queryParam("sessionToken", session);
    Map<?, ?> out = RestClient.create()
            .get()
            .uri(builder.build().encode().toUri())
            .header("X-Goog-Api-Key", mapsApiKey)
            .header("X-Goog-FieldMask", "formattedAddress,location")
            .retrieve()
            .body(Map.class);
    return ApiResponseDto.success(TransportPlaceMapper.googleDetails(out, placeId));
  }

  private boolean validPlaceCoordinates(Double latitude, Double longitude) {
    return latitude != null && longitude != null
        && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180
        && !(latitude == 0 && longitude == 0);
  }

  public ApiResponseDto<?> previewPath(TransportPathPreviewRequestDto b) {
    List<double[]> clean = validPathCoordinates(b.getPoints());
    if (clean.size() < 2) return straightPathResponse(clean);
    Map<?, ?> route = requestRoadRoute(clean);
    return roadRouteResponse(route);
  }

  /** Keeps only parseable coordinates that fall within latitude and longitude bounds. */
  private List<double[]> validPathCoordinates(List<?> points) {
    List<double[]> clean = new ArrayList<>();
    for (Object o : points == null ? List.of() : points)
      if (o instanceof com.ellifo.backend.dto.TransportPointRequestDto p) {
        Object la = p.getLatitude() == null ? p.getLat() : p.getLatitude(),
            lo = p.getLongitude() == null ? p.getLng() : p.getLongitude();
        try {
          double lat = Double.parseDouble(String.valueOf(la)),
              lng = Double.parseDouble(String.valueOf(lo));
          if (Math.abs(lat) <= 90 && Math.abs(lng) <= 180 && !(lat == 0 && lng == 0))
            clean.add(new double[] {lat, lng});
        } catch (Exception ignored) {
        }
      }
    return clean;
  }

  /** Returns the supplied points unchanged when routing is unavailable for fewer than two points. */
  private ApiResponseDto<?> straightPathResponse(List<double[]> clean) {
    return ApiResponseDto.success(Map.of(
        "geometry", clean.stream().map(point -> List.of(point[0], point[1])).toList(),
        "distance_m", 0,
        "duration_s", 0,
        "legs", List.of(),
        "source", "none"));
  }

  /** Requests a driving route for the validated coordinates from OSRM. */
  private Map<?, ?> requestRoadRoute(List<double[]> clean) {
    String coords =
        clean.stream()
            .map(p -> p[1] + "," + p[0])
            .collect(java.util.stream.Collectors.joining(";"));
    Map<?, ?> body = RestClient.create()
        .get()
        .uri("https://router.project-osrm.org/route/v1/driving/"
            + coords + "?overview=full&geometries=geojson&steps=false")
        .header("User-Agent", "Ellifo-School-ERP/1.0")
        .retrieve()
        .body(Map.class);
    return (Map<?, ?>) ((List<?>) body.get("routes")).get(0);
  }

  /** Converts the OSRM route payload into the API geometry, distance, duration, and leg values. */
  private ApiResponseDto<?> roadRouteResponse(Map<?, ?> route) {
    Map<?, ?> geom = (Map<?, ?>) route.get("geometry");
    List<List<Double>> path =
        ((List<?>) geom.get("coordinates"))
            .stream()
                .map(
                    c -> {
                      List<?> x = (List<?>) c;
                      return List.of(
                          ((Number) x.get(1)).doubleValue(), ((Number) x.get(0)).doubleValue());
                    })
                .toList();
    List<Map<String, Object>> legs =
        ((List<?>) route.get("legs"))
            .stream()
                .map(
                    x -> {
                      Map<?, ?> l = (Map<?, ?>) x;
                      return Map.<String, Object>of(
                          "distance_m",
                          Math.round(((Number) l.get("distance")).doubleValue()),
                          "duration_s",
                          Math.round(((Number) l.get("duration")).doubleValue()));
                    })
                .toList();
    return ApiResponseDto.success(
        Map.of(
            "geometry",
            path,
            "distance_m",
            Math.round(((Number) route.get("distance")).doubleValue()),
            "duration_s",
            Math.round(((Number) route.get("duration")).doubleValue()),
            "legs",
            legs,
            "source",
            "osrm"));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> drivers() {
    return ApiResponseDto.success(
        users
            .findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(
                current.organizationId(), List.of("STUDENT", "PARENT", "ADMIN"))
            .stream()
            .filter(User::isActive)
            .filter(user -> "DRIVER".equalsIgnoreCase(user.getRole()))
            .map(this::userView)
            .toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> vehicles(String query, Boolean active) {
    List<Map<String, Object>> out =
        vehicles.findFilteredByOrganization(current.organizationId(), query, active).stream()
            .map(this::vehicleView)
            .toList();
    return ApiResponseDto.success(out);
  }

  @Transactional
  public ApiResponseDto<?> saveVehicle(Integer id, TransportVehicleRequestDto b) {
    Vehicle v =
        id == null
            ? new Vehicle()
            : vehicles
                .findByIdAndOrganizationId(id, current.organizationId())
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found"));
    v.setOrganizationId(current.organizationId());
    if (b.getVehicleNumber() != null) v.setVehicleNumber(b.getVehicleNumber());
    if (v.getVehicleNumber() == null || v.getVehicleNumber().isBlank())
      throw new IllegalArgumentException("Vehicle number is required");
    if (b.getName() != null) v.setName(java.util.Objects.toString(b.getName(), null));
    if (b.getVehicleType() != null) v.setVehicleType(java.util.Objects.toString(b.getVehicleType(), null));
    if (b.getCapacity() != null) v.setCapacity(b.getCapacity());
    if (b.getDriverId() != null) {
      User driver = users.findByIdAndOrganization_Id(b.getDriverId(), current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Selected driver was not found"));
      if (!"DRIVER".equalsIgnoreCase(driver.getRole()))
        throw new IllegalArgumentException("The selected user must have the Driver role");
    }
    v.setDriverId(b.getDriverId());
    if (b.getHelperName() != null) v.setHelperName(java.util.Objects.toString(b.getHelperName(), null));
    if (b.getHelperPhone() != null) v.setHelperPhone(java.util.Objects.toString(b.getHelperPhone(), null));
    if (b.getActive() != null) v.setActive(b.getActive());
    vehicles.save(v);
    return ApiResponseDto.success(id == null ? "Vehicle added" : "Vehicle updated", vehicleView(v));
  }

  @Transactional
  public ApiResponseDto<?> deleteVehicle(Integer id) {
    Vehicle v =
        vehicles
            .findByIdAndOrganizationId(id, current.organizationId())
            .orElseThrow(() -> new IllegalArgumentException("Vehicle not found"));
    v.setActive(false);
    vehicles.save(v);
    return ApiResponseDto.success("Vehicle deleted", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> routes(String query, Boolean active) {
    List<TransportRoute> rows = routes.findFilteredByOrganization(
        current.organizationId(), query, active);
    return ApiResponseDto.success(
        routeViews(rows));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> route(Integer id) {
    return ApiResponseDto.success(routeView(routeEntity(id), true));
  }

  @Transactional
  public ApiResponseDto<?> saveRoute(Integer id, TransportRouteRequestDto b) {
    TransportRoute r = id == null ? new TransportRoute() : routeEntity(id);
    r.setOrganizationId(current.organizationId());
    if (b.getName() != null) r.setName(java.util.Objects.toString(b.getName(), null));
    if (r.getName() == null || r.getName().isBlank())
      throw new IllegalArgumentException("Route name is required");
    if (b.getCode() != null) r.setCode(java.util.Objects.toString(b.getCode(), null));
    if (b.getDescription() != null) r.setDescription(java.util.Objects.toString(b.getDescription(), null));
    if (b.getVehicleId() != null) {
      if (vehicles.findByIdAndOrganizationId(b.getVehicleId(), current.organizationId()).isEmpty())
        throw new IllegalArgumentException("Selected vehicle was not found");
    }
    r.setVehicleId(b.getVehicleId());
    if (b.getDriverId() != null) {
      User driver = users.findByIdAndOrganization_Id(b.getDriverId(), current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Selected driver was not found"));
      if (!"DRIVER".equalsIgnoreCase(driver.getRole()))
        throw new IllegalArgumentException("Selected driver was not found (the user must have the Driver role)");
    }
    r.setDriverId(b.getDriverId());
    if (b.getActive() != null) r.setActive(b.getActive());
    routes.save(r);
    if (b.getStops() != null) {
      if (b.getStops().isEmpty())
        throw new IllegalArgumentException("Add at least one stop to the route");
      List<RouteStop> existingStops = routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(
          current.organizationId(), r.getId());
      Map<Integer, RouteStop> existingById = existingStops.stream()
          .collect(java.util.stream.Collectors.toMap(RouteStop::getId, stop -> stop));
      Set<Integer> retainedIds = b.getStops().stream().map(TransportRouteStopRequestDto::getId)
          .filter(Objects::nonNull).filter(existingById::containsKey)
          .collect(java.util.stream.Collectors.toSet());
      List<RouteStop> removed = existingStops.stream()
          .filter(stop -> !retainedIds.contains(stop.getId())).toList();
      List<Integer> removedIds = removed.stream().map(RouteStop::getId).toList();
      if (!removedIds.isEmpty()) {
        List<StudentTransport> affected = assignments.findAllByOrganizationIdAndStopIdIn(
            current.organizationId(), removedIds);
        if (!affected.isEmpty()) {
          RouteStop stop = removed.stream()
              .filter(candidate -> affected.stream().anyMatch(a ->
                  Objects.equals(a.getStopId(), candidate.getId())))
              .findFirst().orElse(removed.get(0));
          throw new IllegalArgumentException(
              affected.size() + " student(s) are assigned to the stop \"" + stop.getName()
                  + "\". Move them to another stop before removing it.");
        }
        routeStops.deleteAll(removed);
      }
      List<RouteStop> toSave = new ArrayList<>();
      for (int i = 0; i < b.getStops().size(); i++) {
        var x = b.getStops().get(i);
        String stopName = Objects.toString(x.getName(), "").trim();
        if (stopName.isEmpty())
          throw new IllegalArgumentException("Stop " + (i + 1) + " needs a name");
        if (x.getLatitude() == null || x.getLongitude() == null
            || x.getLatitude().abs().compareTo(BigDecimal.valueOf(90)) > 0
            || x.getLongitude().abs().compareTo(BigDecimal.valueOf(180)) > 0)
          throw new IllegalArgumentException("Stop \"" + stopName + "\" needs a location on the map");
        RouteStop s = x.getId() == null ? null : existingById.get(x.getId());
        if (s == null) s = new RouteStop();
        s.setOrganizationId(current.organizationId());
        s.setRouteId(r.getId());
        s.setName(stopName);
        s.setLandmark(java.util.Objects.toString(x.getLandmark(), null));
        s.setLatitude(x.getLatitude());
        s.setLongitude(x.getLongitude());
        s.setSequence(x.getSequence() == null ? i : x.getSequence());
        s.setSchool(Boolean.TRUE.equals(x.getSchool()));
        s.setPickupTime(java.util.Objects.toString(x.getPickupTime(), null));
        s.setDropTime(java.util.Objects.toString(x.getDropTime(), null));
        if (x.getRadiusMeters() != null)
          s.setRadiusMeters(Math.min(1000, Math.max(30, x.getRadiusMeters())));
        toSave.add(s);
      }
      if (!toSave.isEmpty()) routeStops.saveAll(toSave);
      List<List<Double>> geometry = b.getPathGeometry();
      if (geometry == null || geometry.isEmpty()) {
        geometry = toSave.stream().map(stop -> List.of(
            stop.getLatitude().doubleValue(), stop.getLongitude().doubleValue())).toList();
        r.setDistanceMeters(null);
        r.setDurationSeconds(null);
      } else {
        if (geometry.size() > 10000 || geometry.stream().anyMatch(point -> point == null
            || point.size() != 2 || point.get(0) == null || point.get(1) == null
            || !Double.isFinite(point.get(0)) || !Double.isFinite(point.get(1))
            || Math.abs(point.get(0)) > 90 || Math.abs(point.get(1)) > 180))
          throw new IllegalArgumentException("Route path contains invalid coordinates");
        r.setDistanceMeters(b.getDistanceMeters() == null ? null : Math.max(0, b.getDistanceMeters()));
        r.setDurationSeconds(b.getDurationSeconds() == null ? null : Math.max(0, b.getDurationSeconds()));
      }
      r.setPathGeometry(geometry);
      routes.save(r);
    }
    return ApiResponseDto.success(
        id == null ? "Route created" : "Route updated", routeView(r, true));
  }

  @Transactional
  public ApiResponseDto<?> deleteRoute(Integer id) {
    TransportRoute r = routeEntity(id);
    r.setActive(false);
    routes.save(r);
    return ApiResponseDto.success("Route deleted", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> assignments(TransportAssignmentsQueryDto q) {
    int org = current.organizationId(),
        page = bounded(q.getPage(), 1, 1, 100000),
        limit = bounded(q.getLimit(), 50, 1, 500);
    String search = Objects.requireNonNullElse(q.getSearch(), "").toLowerCase(Locale.ROOT);
    List<StudentTransport> assignmentRows = assignments.findAllByOrganizationId(org).stream()
        .filter(StudentTransport::isActive)
        .filter(a -> q.getRouteId() == null || Objects.equals(a.getRouteId(), q.getRouteId()))
        .filter(a -> q.getStopId() == null || Objects.equals(a.getStopId(), q.getStopId()))
        .toList();
    List<Integer> studentIds = assignmentRows.stream().map(StudentTransport::getStudentId).distinct().toList();
    Map<Integer, Student> studentById = students.findAllByOrganization_IdAndIdIn(org, studentIds).stream()
        .collect(java.util.stream.Collectors.toMap(Student::getId, s -> s));
    List<Integer> routeIds = assignmentRows.stream().map(StudentTransport::getRouteId).distinct().toList();
    Map<Integer, TransportRoute> routeById = routes.findAllByOrganizationIdAndIdIn(org, routeIds).stream()
        .collect(java.util.stream.Collectors.toMap(TransportRoute::getId, r -> r));
    Map<String, RouteStop> stopByRouteAndId = routeStops.findAllByOrganizationIdAndRouteIdInOrderBySequence(org, routeIds)
        .stream().collect(java.util.stream.Collectors.toMap(
            s -> s.getRouteId() + ":" + s.getId(), s -> s, (left, right) -> left));
    List<Map<String, Object>> all = assignmentRows.stream()
        .filter(a -> studentById.containsKey(a.getStudentId()))
        .filter(a -> {
          Student s = studentById.get(a.getStudentId());
          return search.isBlank() || (s.getFirstName() + " " + s.getLastName() + " "
              + Objects.toString(s.getAdmissionNumber(), "") + " "
              + Objects.toString(s.getRollNumber(), "")).toLowerCase(Locale.ROOT).contains(search);
        })
        .sorted(Comparator.comparing(a -> studentById.get(a.getStudentId()).getFirstName(), String.CASE_INSENSITIVE_ORDER))
        .map(a -> assignmentView(a, studentById.get(a.getStudentId()), routeById.get(a.getRouteId()),
            stopByRouteAndId.get(a.getRouteId() + ":" + a.getStopId())))
        .toList();
    int total = all.size(),
        from = Math.min((page - 1) * limit, total),
        to = Math.min(from + limit, total);
    return ApiResponseDto.success(all.subList(from, to))
        .withExtra(
            "pagination",
            Map.of(
                "total",
                total,
                "page",
                page,
                "limit",
                limit,
                "totalPages",
                (int) Math.ceil((double) total / limit)));
  }

  @Transactional
  public ApiResponseDto<?> assign(TransportAssignmentRequestDto b) {
    List<Integer> ids = b.getStudentIds() != null ? b.getStudentIds()
        : b.getStudentId() == null ? List.of() : List.of(b.getStudentId());
    if (b.getRouteId() == null || b.getStopId() == null)
      throw new IllegalArgumentException("route_id and stop_id are required");
    int route = b.getRouteId(), stop = b.getStopId();
    TransportRoute routeEntity = routeEntity(route);
    RouteStop selectedStop = routeStops.findById(stop)
        .filter(row -> row.getOrganizationId().equals(current.organizationId())
            && row.getRouteId().equals(route))
        .orElseThrow(() -> new IllegalArgumentException("Route stop not found"));
    List<Integer> studentIds = ids.stream().filter(Objects::nonNull).distinct().toList();
    List<Student> existingStudents = students.findAllByOrganization_IdAndIdIn(current.organizationId(), studentIds);
    if (existingStudents.size() != studentIds.size())
      throw new IllegalArgumentException("Student not found");
    Map<Integer, StudentTransport> existingByStudent = assignments
        .findAllByOrganizationIdAndStudentIdIn(current.organizationId(), studentIds).stream()
        .collect(java.util.stream.Collectors.toMap(StudentTransport::getStudentId, a -> a, (a, b2) -> a));
    List<Map<String, Object>> saved = new ArrayList<>();
    List<StudentTransport> changed = new ArrayList<>();
    for (Integer sid : studentIds) {
      StudentTransport a = existingByStudent.getOrDefault(sid, new StudentTransport());
      a.setOrganizationId(current.organizationId());
      a.setStudentId(sid);
      a.setRouteId(route);
      a.setStopId(stop);
      a.setTripType(Objects.requireNonNullElse(java.util.Objects.toString(b.getTripType(), null), "BOTH"));
      a.setActive(true);
      changed.add(a);
    }
    assignments.saveAll(changed);
    Map<Integer, Student> studentById = existingStudents.stream()
        .collect(java.util.stream.Collectors.toMap(Student::getId, student -> student));
    saved.addAll(changed.stream()
        .map(row -> assignmentView(row, studentById.get(row.getStudentId()), routeEntity, selectedStop))
        .toList());
    return ApiResponseDto.success("Students assigned", saved);
  }

  @Transactional
  public ApiResponseDto<?> unassign(Integer id) {
    StudentTransport a =
        assignments
            .findById(id)
            .filter(x -> x.getOrganizationId().equals(current.organizationId()))
            .orElseThrow(() -> new IllegalArgumentException("Assignment not found"));
    a.setActive(false);
    assignments.save(a);
    return ApiResponseDto.success("Assignment removed", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> searchStudents(String query, int requestedLimit, boolean unassigned) {
    String search = Objects.requireNonNullElse(query, "").toLowerCase(Locale.ROOT);
    int limit = bounded(requestedLimit, 50, 1, 200), org = current.organizationId();
    List<Student> candidates = students.findAllByOrganization_IdAndStatusIgnoreCase(org, "ACTIVE");
    Map<Integer, StudentTransport> assignmentByStudent = activeAssignmentsByStudent(org, candidates);
    Map<Integer, TransportRoute> routeById = routesForAssignments(org, assignmentByStudent);
    Map<String, RouteStop> stopByRouteAndId = stopsForAssignments(org, assignmentByStudent);
    List<Map<String, Object>> result = candidates.stream()
        .filter(student -> matchesTransportStudentSearch(student, search))
        .filter(student -> !unassigned || !assignmentByStudent.containsKey(student.getId()))
        .limit(limit)
        .map(student -> transportSearchStudentView(student, assignmentByStudent, routeById, stopByRouteAndId))
        .toList();
    return ApiResponseDto.success(result);
  }

  private Map<Integer, StudentTransport> activeAssignmentsByStudent(Integer organizationId, List<Student> candidates) {
    List<Integer> studentIds = candidates.stream().map(Student::getId).toList();
    return assignments.findAllByOrganizationIdAndStudentIdIn(organizationId, studentIds).stream()
        .filter(StudentTransport::isActive)
        .collect(java.util.stream.Collectors.toMap(StudentTransport::getStudentId, assignment -> assignment, (first, ignored) -> first));
  }

  private Map<Integer, TransportRoute> routesForAssignments(
      Integer organizationId, Map<Integer, StudentTransport> assignmentsByStudent) {
    List<Integer> routeIds = assignmentsByStudent.values().stream()
        .map(StudentTransport::getRouteId).distinct().toList();
    return routes.findAllByOrganizationIdAndIdIn(organizationId, routeIds).stream()
        .collect(java.util.stream.Collectors.toMap(TransportRoute::getId, route -> route));
  }

  private Map<String, RouteStop> stopsForAssignments(
      Integer organizationId, Map<Integer, StudentTransport> assignmentsByStudent) {
    List<Integer> routeIds = assignmentsByStudent.values().stream()
        .map(StudentTransport::getRouteId).distinct().toList();
    return routeStops.findAllByOrganizationIdAndRouteIdInOrderBySequence(organizationId, routeIds)
        .stream().collect(java.util.stream.Collectors.toMap(
            stop -> stop.getRouteId() + ":" + stop.getId(), stop -> stop, (first, ignored) -> first));
  }

  private boolean matchesTransportStudentSearch(Student student, String search) {
    String searchable = student.getFirstName() + " " + student.getLastName() + " "
        + Objects.toString(student.getAdmissionNumber(), "") + " "
        + Objects.toString(student.getRollNumber(), "") + " "
        + Objects.toString(student.getClassName(), "");
    return searchable.toLowerCase(Locale.ROOT).contains(search);
  }

  private Map<String, Object> transportSearchStudentView(
      Student student,
      Map<Integer, StudentTransport> assignmentsByStudent,
      Map<Integer, TransportRoute> routeById,
      Map<String, RouteStop> stopByRouteAndId) {
    Map<String, Object> row = new LinkedHashMap<>(studentView(student));
    StudentTransport assignment = assignmentsByStudent.get(student.getId());
    if (assignment != null) {
      RouteStop stop = stopByRouteAndId.get(assignment.getRouteId() + ":" + assignment.getStopId());
      Map<String, Object> info = new LinkedHashMap<>();
      info.put("id", assignment.getId());
      info.put("route_id", assignment.getRouteId());
      info.put("route_name", routeById.containsKey(assignment.getRouteId())
          ? routeById.get(assignment.getRouteId()).getName() : null);
      info.put("stop_id", assignment.getStopId());
      info.put("stop_name", stop == null ? null : stop.getName());
      info.put("trip_type", assignment.getTripType());
      row.put("assignment", info);
    }
    return row;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> trips(TransportTripsQueryDto q) {
    int pageNumber = q.getPage(), limit = q.getLimit();
    LocalDate from = q.getDate() == null ? q.getFrom() : q.getDate();
    LocalDate to = q.getDate() == null ? q.getTo() : q.getDate();
    var all = trips.findFilteredByOrganization(current.organizationId(), from, to, q.getStatus(),
        q.getRouteId(), q.getTripType(), !staffCanView(), current.userId(),
        org.springframework.data.domain.PageRequest.of(pageNumber - 1, limit));
    return ApiResponseDto.success(
            tripViews(all.getContent(), true))
        .withExtra(
            "pagination",
            Map.of(
                "total",
                all.getTotalElements(),
                "page",
                pageNumber,
                "limit",
                limit,
                "totalPages",
                all.getTotalPages()));
  }

  private int bounded(String raw, int fallback, int min, int max) {
    try {
      return Math.max(min, Math.min(max, Integer.parseInt(raw)));
    } catch (Exception e) {
      return fallback;
    }
  }

  private int bounded(Integer value, int fallback, int min, int max) {
    return value == null ? fallback : Math.max(min, Math.min(max, value));
  }

  @Transactional
  public ApiResponseDto<?> startTrip(TransportTripStartRequestDto b) {
    if (b.getRouteId() == null) throw new IllegalArgumentException("route_id is required");
    int rid = b.getRouteId();
    TransportRoute r = routeEntity(rid);
    if (!staffCanView() && !Objects.equals(r.getDriverId(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException("Access denied");
    if (!r.isActive()) throw new IllegalArgumentException("Activate this route before starting a trip");
    String tripType = Objects.requireNonNullElse(b.getTripType(), "PICKUP").toUpperCase(Locale.ROOT);
    if (!Set.of("PICKUP", "DROP").contains(tripType))
      throw new IllegalArgumentException("Trip type must be PICKUP or DROP");
    TransportTrip t = new TransportTrip();
    t.setOrganizationId(current.organizationId());
    t.setRouteId(rid);
    t.setVehicleId(r.getVehicleId());
    t.setDriverId(r.getDriverId());
    t.setTripType(tripType);
    t.setTripDate(LocalDate.now());
    t.setStartedAt(Instant.now());
    t.setStartedBy(current.userId());
    t.setStatus("IN_PROGRESS");
    trips.save(t);
    List<RouteStop> stops =
        routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(current.organizationId(), rid);
    List<RouteStop> orderedStops = new ArrayList<>(stops);
    if ("DROP".equals(tripType)) Collections.reverse(orderedStops);
    List<TripStop> newStops = new ArrayList<>();
    for (RouteStop s : orderedStops) {
      TripStop ts = new TripStop();
      ts.setTripId(t.getId());
      ts.setStopId(s.getId());
      ts.setSequence(newStops.size() + 1);
      newStops.add(ts);
    }
    if (!newStops.isEmpty()) tripStops.saveAll(newStops);
    List<StudentTransport> routeAssignments = assignments.findAllByOrganizationId(current.organizationId()).stream()
        .filter(StudentTransport::isActive).filter(a -> a.getRouteId().equals(rid))
        .filter(a -> "BOTH".equalsIgnoreCase(a.getTripType()) || tripType.equalsIgnoreCase(a.getTripType()))
        .toList();
    List<TripStudent> newStudents = new ArrayList<>();
    for (StudentTransport a : routeAssignments)
      if (a.isActive() && a.getRouteId().equals(rid)) {
        TripStudent ts = new TripStudent();
        ts.setTripId(t.getId());
        ts.setStudentId(a.getStudentId());
        ts.setStopId(a.getStopId());
        newStudents.add(ts);
      }
    if (!newStudents.isEmpty()) tripStudents.saveAll(newStudents);
    return ApiResponseDto.success("Trip started", tripView(t, true));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> trip(Integer id, boolean trail) {
    TransportTrip t = tripEntity(id);
    if (!staffCanView() && !Objects.equals(t.getDriverId(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException("Access denied");
    return ApiResponseDto.success(tripView(t, trail));
  }

  @Transactional
  public ApiResponseDto<?> location(Integer id, TransportLocationRequestDto b) {
    TransportTrip t = operableTrip(id);
    TripLocation l = new TripLocation();
    l.setTripId(id);
    l.setLatitude(b.getLatitude());
    l.setLongitude(b.getLongitude());
    l.setSpeed(b.getSpeed());
    l.setHeading(b.getHeading());
    l.setAccuracy(b.getAccuracy());
    l.setRecordedAt(Instant.now());
    locations.save(l);
    t.setCurrentLatitude(l.getLatitude());
    t.setCurrentLongitude(l.getLongitude());
    t.setCurrentSpeed(l.getSpeed());
    t.setCurrentHeading(l.getHeading());
    t.setLastLocationAt(l.getRecordedAt());
    trips.save(t);
    return ApiResponseDto.success("Location recorded", tripView(t, false));
  }

  @Transactional
  public ApiResponseDto<?> markStop(Integer id, Integer stopId, String action) {
    operableTrip(id);
    TripStop s =
        tripStops.findAllForOrganization(id, current.organizationId()).stream()
            .filter(x -> x.getStopId().equals(stopId))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Trip stop not found"));
    switch (action) {
      case "arrive" -> {
        s.setStatus("ARRIVED");
        s.setArrivedAt(Instant.now());
      }
      case "depart" -> {
        s.setStatus("DEPARTED");
        s.setDepartedAt(Instant.now());
      }
      case "skip" -> s.setStatus("SKIPPED");
      case "reset" -> {
        s.setStatus("PENDING");
        s.setArrivedAt(null);
        s.setDepartedAt(null);
      }
      default -> throw new IllegalArgumentException("Invalid stop action");
    }
    tripStops.save(s);
    return ApiResponseDto.success("Stop updated", Map.of("id", s.getId(), "status", s.getStatus()));
  }

  @Transactional
  public ApiResponseDto<?> markStudent(Integer id, Integer studentId, TransportStudentTripRequestDto b) {
    operableTrip(id);
    TripStudent s =
        tripStudents.findAllForOrganization(id, current.organizationId()).stream()
            .filter(x -> x.getStudentId().equals(studentId))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Trip student not found"));
    String status = java.util.Objects.toString(b.getStatus(), null).toUpperCase(Locale.ROOT);
    s.setStatus(status);
    if (status.contains("BOARD")) s.setBoardedAt(Instant.now());
    if (status.contains("DROP")) s.setDroppedAt(Instant.now());
    tripStudents.save(s);
    return ApiResponseDto.success(
        "Student status updated", Map.of("id", s.getId(), "status", s.getStatus()));
  }

  @Transactional
  public ApiResponseDto<?> end(Integer id, boolean cancel) {
    TransportTrip t = operableTrip(id);
    t.setStatus(cancel ? "CANCELLED" : "COMPLETED");
    t.setEndedAt(Instant.now());
    trips.save(t);
    return ApiResponseDto.success(cancel ? "Trip cancelled" : "Trip ended", tripView(t, true));
  }

  public ApiResponseDto<?> family(boolean withPath) {
    User u = current.requireUser(current.userId());
    if (!Set.of("STUDENT", "PARENT").contains(current.role()))
      throw new org.springframework.security.access.AccessDeniedException(
          "Only students and parents have this view");
    Integer organizationId = current.organizationId();
    List<Student> kids = familyStudents(u, organizationId);
    Map<Integer, StudentTransport> assignmentsByStudent = activeAssignmentsByStudent(kids, organizationId);
    List<Integer> routeIds = assignmentsByStudent.values().stream()
        .map(StudentTransport::getRouteId).distinct().toList();
    Map<Integer, TransportRoute> routesById = routes.findAllByOrganizationIdAndIdIn(
            organizationId, routeIds).stream()
        .collect(java.util.stream.Collectors.toMap(TransportRoute::getId, route -> route));
    Map<Integer, List<RouteStop>> stopsByRoute = routeStops
        .findAllByOrganizationIdAndRouteIdInOrderBySequence(organizationId, routeIds).stream()
        .collect(java.util.stream.Collectors.groupingBy(RouteStop::getRouteId));
    Map<Integer, Vehicle> vehiclesById = vehicles.findAllByOrganizationId(organizationId).stream()
        .collect(java.util.stream.Collectors.toMap(Vehicle::getId, vehicle -> vehicle));
    Map<Integer, User> driversById = users.findAllByOrganization_Id(organizationId).stream()
        .collect(java.util.stream.Collectors.toMap(User::getId, driver -> driver));
    List<TransportTrip> todayTrips = trips
        .findAllByOrganizationIdAndTripDate(organizationId, LocalDate.now()).stream()
        .filter(trip -> routeIds.contains(trip.getRouteId())).toList();
    Map<Integer, List<TransportTrip>> todaysTripsByRoute = todayTrips.stream()
        .collect(java.util.stream.Collectors.groupingBy(TransportTrip::getRouteId));
    List<TransportTrip> liveTrips = todayTrips.stream()
        .filter(trip -> "IN_PROGRESS".equals(trip.getStatus())).toList();
    List<Map<String, Object>> todayTripViews = tripViews(liveTrips, false);
    Map<Integer, Map<String, Object>> tripViewById = new HashMap<>();
    for (int index = 0; index < liveTrips.size(); index++)
      tripViewById.put(liveTrips.get(index).getId(), todayTripViews.get(index));
    List<Map<String, Object>> children = new ArrayList<>();
    for (Student st : kids) {
      children.add(familyChild(
          st, assignmentsByStudent.get(st.getId()), routesById,
          vehiclesById, driversById, todaysTripsByRoute, stopsByRoute, tripViewById, withPath));
    }
    return ApiResponseDto.success(Map.of("children", children));
  }

  /** Finds the student or parent-linked children represented by the authenticated account. */
  private List<Student> familyStudents(User user, Integer organizationId) {
    return "STUDENT".equals(current.role())
        ? students.findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, user.getEmail())
            .map(List::of)
            .orElse(List.of())
        : students.findAllByOrganization_IdAndParentEmailIgnoreCase(organizationId, user.getEmail());
  }

  /** Loads active transport assignments once and indexes them by student ID. */
  private Map<Integer, StudentTransport> activeAssignmentsByStudent(
      List<Student> children, Integer organizationId) {
    Set<Integer> childIds = children.stream().map(Student::getId).collect(java.util.stream.Collectors.toSet());
    Map<Integer, StudentTransport> byStudent = new HashMap<>();
    for (StudentTransport assignment : assignments.findAllByOrganizationId(organizationId)) {
      if (assignment.isActive() && childIds.contains(assignment.getStudentId())) {
        byStudent.putIfAbsent(assignment.getStudentId(), assignment);
      }
    }
    return byStudent;
  }

  /** Builds one family child row from the already loaded route, stop, driver, vehicle, and trip data. */
  private Map<String, Object> familyChild(
      Student student,
      StudentTransport assignment,
      Map<Integer, TransportRoute> routesById,
      Map<Integer, Vehicle> vehiclesById,
      Map<Integer, User> driversById,
      Map<Integer, List<TransportTrip>> todaysTripsByRoute,
      Map<Integer, List<RouteStop>> stopsByRoute,
      Map<Integer, Map<String, Object>> tripViewById,
      boolean withPath) {
    Map<String, Object> child = new LinkedHashMap<>();
    child.put("student", studentView(student));
    child.put("assigned", assignment != null);
    if (assignment == null) return child;
    TransportRoute route = routesById.get(assignment.getRouteId());
    RouteStop stop = stopsByRoute.getOrDefault(assignment.getRouteId(), List.of()).stream()
        .filter(candidate -> candidate.getId().equals(assignment.getStopId()))
        .findFirst().orElse(null);
    Vehicle vehicle = route == null ? null : vehiclesById.get(route.getVehicleId());
    User driver = route == null ? null : driversById.get(route.getDriverId());
    child.put("trip_type", assignment.getTripType());
    Map<String, Object> familyRoute = route == null ? null : routeView(
        route, true, stopsByRoute.getOrDefault(route.getId(), List.of()));
    if (familyRoute != null && !withPath) familyRoute.remove("path_geometry");
    child.put("route", familyRoute);
    child.put("stop", stop == null ? null : stopView(stop));
    child.put("vehicle", vehicle == null ? null : vehicleView(vehicle));
    child.put("driver", driver == null ? null : userView(driver));
    List<TransportTrip> todays = todaysTripsByRoute.getOrDefault(assignment.getRouteId(), List.of());
    TransportTrip live = todays.stream()
        .filter(trip -> "IN_PROGRESS".equals(trip.getStatus()))
        .findFirst()
        .orElse(null);
    child.put("live_trip", live == null ? null : tripViewById.get(live.getId()));
    child.put("today_trips", todays.stream().map(this::todayTripView).toList());
    return child;
  }

  private Map<String, Object> todayTripView(TransportTrip trip) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", trip.getId());
    row.put("trip_type", trip.getTripType());
    row.put("status", trip.getStatus());
    row.put("started_at", trip.getStartedAt());
    row.put("ended_at", trip.getEndedAt());
    return row;
  }

  public ApiResponseDto<?> driverToday() {
    List<TransportTrip> rows = trips.findAllByOrganizationIdAndTripDate(
        current.organizationId(), LocalDate.now()).stream()
        .filter(t -> Objects.equals(t.getDriverId(), current.userId())).toList();
    return ApiResponseDto.success(
        tripViews(rows, true));
  }

  private TransportRoute routeEntity(Integer id) {
    return routes
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Route not found"));
  }

  private TransportTrip tripEntity(Integer id) {
    return trips
        .findByIdAndOrganizationId(id, current.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Trip not found"));
  }

  private boolean staffCanView() {
    try {
      permissionEvaluator.requireAny(
          SecurityContextHolder.getContext().getAuthentication(),
          true,
          "VIEW_TRANSPORT",
          "EDIT_TRANSPORT",
          "ADD_TRANSPORT");
      return true;
    } catch (org.springframework.security.access.AccessDeniedException e) {
      return false;
    }
  }

  private TransportTrip operableTrip(Integer id) {
    TransportTrip t = tripEntity(id);
    boolean staff;
    try {
      permissionEvaluator.requireAny(
          SecurityContextHolder.getContext().getAuthentication(),
          true,
          "EDIT_TRANSPORT",
          "ADD_TRANSPORT");
      staff = true;
    } catch (org.springframework.security.access.AccessDeniedException e) {
      staff = false;
    }
    if (!staff && !Objects.equals(t.getDriverId(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException("Access denied");
    return t;
  }

  private Map<String, Object> routeView(TransportRoute r, boolean withStops) {
    List<RouteStop> stops = withStops
        ? routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(r.getOrganizationId(), r.getId())
        : List.of();
    return routeView(r, withStops, stops);
  }

  private List<Map<String, Object>> routeViews(List<TransportRoute> rows) {
    if (rows.isEmpty()) return List.of();
    List<Integer> routeIds = rows.stream().map(TransportRoute::getId).toList();
    Map<Integer, List<RouteStop>> stopsByRoute = routeStops
        .findAllByOrganizationIdAndRouteIdInOrderBySequence(current.organizationId(), routeIds)
        .stream().collect(java.util.stream.Collectors.groupingBy(RouteStop::getRouteId));
    return rows.stream().map(route -> routeView(
        route, true, stopsByRoute.getOrDefault(route.getId(), List.of()))).toList();
  }

  private Map<String, Object> routeView(
      TransportRoute r, boolean withStops, List<RouteStop> stops) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", r.getId());
    m.put("organization_id", r.getOrganizationId());
    m.put("name", r.getName());
    m.put("code", r.getCode());
    m.put("description", r.getDescription());
    m.put("vehicle_id", r.getVehicleId());
    m.put("driver_id", r.getDriverId());
    m.put("path_geometry", r.getPathGeometry());
    m.put("distance_m", r.getDistanceMeters());
    m.put("duration_s", r.getDurationSeconds());
    m.put("is_active", r.isActive());
    if (withStops) m.put("stops", stops.stream().map(this::stopView).toList());
    return m;
  }

  private Map<String, Object> vehicleView(Vehicle v) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", v.getId());
    m.put("organization_id", v.getOrganizationId());
    m.put("vehicle_number", v.getVehicleNumber());
    m.put("name", v.getName());
    m.put("vehicle_type", v.getVehicleType());
    m.put("capacity", v.getCapacity());
    m.put("driver_id", v.getDriverId());
    m.put("helper_name", v.getHelperName());
    m.put("helper_phone", v.getHelperPhone());
    m.put("is_active", v.isActive());
    return m;
  }

  private Map<String, Object> assignmentView(StudentTransport a) {
    Student st =
        students.findByIdAndOrganization_Id(a.getStudentId(), a.getOrganizationId()).orElse(null);
    TransportRoute route =
        routes.findByIdAndOrganizationId(a.getRouteId(), a.getOrganizationId()).orElse(null);
    RouteStop stop =
        routeStops
            .findAllByOrganizationIdAndRouteIdOrderBySequence(a.getOrganizationId(), a.getRouteId())
            .stream()
            .filter(x -> x.getId().equals(a.getStopId()))
            .findFirst()
            .orElse(null);
    return assignmentView(a, st, route, stop);
  }

  private Map<String, Object> assignmentView(
      StudentTransport a, Student st, TransportRoute route, RouteStop stop) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", a.getId());
    m.put("student_id", a.getStudentId());
    m.put("student", st == null ? null : studentView(st));
    m.put("student_name", st == null ? "" : st.getFirstName() + " " + st.getLastName());
    m.put("route_id", a.getRouteId());
    m.put(
        "route",
        route == null
            ? null
            : Map.of(
                "id",
                route.getId(),
                "name",
                Objects.toString(route.getName(), ""),
                "code",
                Objects.toString(route.getCode(), "")));
    m.put("stop_id", a.getStopId());
    m.put("stop", stop == null ? null : stopView(stop));
    m.put("trip_type", a.getTripType());
    m.put("is_active", a.isActive());
    return m;
  }

  private Map<String, Object> studentView(Student s) {
    return Map.of(
        "id",
        s.getId(),
        "first_name",
        s.getFirstName(),
        "last_name",
        s.getLastName(),
        "roll_number",
        Objects.toString(s.getRollNumber(), ""),
        "class_name",
        Objects.toString(s.getClassName(), ""),
        "section",
        Objects.toString(s.getSection(), ""));
  }

  private Map<String, Object> stopView(RouteStop s) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", s.getId());
    m.put("name", s.getName());
    m.put("landmark", s.getLandmark());
    m.put("latitude", s.getLatitude());
    m.put("longitude", s.getLongitude());
    m.put("sequence", s.getSequence());
    m.put("is_school", s.isSchool());
    m.put("radius_m", s.getRadiusMeters());
    m.put("pickup_time", s.getPickupTime());
    m.put("drop_time", s.getDropTime());
    return m;
  }

  private Map<String, Object> userView(User u) {
    return Map.of(
        "id",
        u.getId(),
        "first_name",
        u.getFirstName(),
        "last_name",
        u.getLastName(),
        "email",
        u.getEmail(),
        "phone",
        Objects.toString(u.getPhone(), ""),
        "role",
        u.getRole());
  }

  private Map<String, Object> tripView(TransportTrip t, boolean trail) {
    return tripViews(List.of(t), trail).get(0);
  }

  /** Resolves all related trip data in batches for list responses. */
  private List<Map<String, Object>> tripViews(List<TransportTrip> rows, boolean includeTrail) {
    if (rows.isEmpty()) return List.of();
    Integer organizationId = current.organizationId();
    List<Integer> tripIds = rows.stream().map(TransportTrip::getId).toList();
    List<Integer> routeIds = rows.stream().map(TransportTrip::getRouteId).filter(Objects::nonNull)
        .distinct().toList();
    List<Integer> vehicleIds = rows.stream().map(TransportTrip::getVehicleId).filter(Objects::nonNull)
        .distinct().toList();
    List<Integer> driverIds = rows.stream().map(TransportTrip::getDriverId).filter(Objects::nonNull)
        .distinct().toList();
    Map<Integer, TransportRoute> routeById = routeIds.isEmpty() ? Map.of()
        : routes.findAllByOrganizationIdAndIdIn(organizationId, routeIds).stream()
            .collect(java.util.stream.Collectors.toMap(TransportRoute::getId, route -> route));
    Map<Integer, List<RouteStop>> routeStopsByRoute = routeIds.isEmpty() ? Map.of()
        : routeStops.findAllByOrganizationIdAndRouteIdInOrderBySequence(organizationId, routeIds)
            .stream().collect(java.util.stream.Collectors.groupingBy(RouteStop::getRouteId));
    Map<Integer, List<TripStop>> stopsByTrip = tripStops.findAllForTrips(tripIds, organizationId)
        .stream().collect(java.util.stream.Collectors.groupingBy(TripStop::getTripId));
    Map<Integer, List<TripStudent>> ridersByTrip = tripStudents.findAllForTrips(tripIds, organizationId)
        .stream().collect(java.util.stream.Collectors.groupingBy(TripStudent::getTripId));
    Map<Integer, Vehicle> vehicleById = vehicleIds.isEmpty() ? Map.of()
        : vehicles.findAllByOrganizationIdAndIdIn(organizationId, vehicleIds).stream()
            .collect(java.util.stream.Collectors.toMap(Vehicle::getId, vehicle -> vehicle));
    Map<Integer, User> driverById = driverIds.isEmpty() ? Map.of()
        : users.findAllByOrganization_IdAndIdIn(organizationId, driverIds).stream()
            .collect(java.util.stream.Collectors.toMap(User::getId, driver -> driver));
    Map<Integer, List<TripLocation>> locationsByTrip = includeTrail
        ? locations.findAllForTrips(tripIds, organizationId).stream()
            .collect(java.util.stream.Collectors.groupingBy(TripLocation::getTripId))
        : Map.of();
    return rows.stream().map(trip -> {
      TransportRoute route = routeById.get(trip.getRouteId());
      if (route == null) throw new IllegalArgumentException("Route not found");
      List<RouteStop> routeStopsForTrip = routeStopsByRoute.getOrDefault(route.getId(), List.of());
      Map<String, Object> response = new LinkedHashMap<>();
      addTripFields(response, trip, route, routeStopsForTrip,
          trip.getVehicleId() == null ? null : vehicleById.get(trip.getVehicleId()),
          trip.getDriverId() == null ? null : driverById.get(trip.getDriverId()));
      addTripParticipants(response, route, routeStopsForTrip,
          stopsByTrip.getOrDefault(trip.getId(), List.of()),
          ridersByTrip.getOrDefault(trip.getId(), List.of()));
      if (includeTrail) response.put("trail", locationsByTrip
          .getOrDefault(trip.getId(), List.of()).stream()
          .map(location -> List.of(location.getLatitude().doubleValue(),
              location.getLongitude().doubleValue())).toList());
      return response;
    }).toList();
  }

  private void addTripFields(
      Map<String, Object> response,
      TransportTrip trip,
      TransportRoute route,
      List<RouteStop> routeStopsForTrip,
      Vehicle vehicle,
      User driver) {
    response.put("id", trip.getId());
    response.put("organization_id", trip.getOrganizationId());
    response.put("route_id", trip.getRouteId());
    response.put("route_name", route.getName());
    response.put("route_code", route.getCode());
    response.put("vehicle_id", trip.getVehicleId());
    response.put("driver_id", trip.getDriverId());
    response.put("trip_type", trip.getTripType());
    response.put("trip_date", trip.getTripDate());
    response.put("status", trip.getStatus());
    response.put("started_at", trip.getStartedAt());
    response.put("ended_at", trip.getEndedAt());
    response.put("distance_travelled_m", trip.getDistanceTravelledMeters());
    response.put("current_latitude", trip.getCurrentLatitude());
    response.put("current_longitude", trip.getCurrentLongitude());
    response.put("last_location_at", trip.getLastLocationAt());
    response.put("route", routeView(route, true, routeStopsForTrip));
    if (vehicle != null) response.put("vehicle", vehicleView(vehicle));
    if (driver != null) response.put("driver", userView(driver));
  }

  private void addTripParticipants(
      Map<String, Object> response,
      TransportRoute route,
      List<RouteStop> routeStopsForTrip,
      List<TripStop> stops,
      List<TripStudent> riders) {
    Map<Integer, RouteStop> routeStopById = routeStopsForTrip.stream()
        .collect(java.util.stream.Collectors.toMap(RouteStop::getId, stop -> stop));
    response.put("stops", tripStopRows(stops, routeStopById));
    List<Integer> studentIds = riders.stream().map(TripStudent::getStudentId).distinct().toList();
    Map<Integer, Student> studentById = studentIds.isEmpty() ? Map.of()
        : students.findAllByOrganization_IdAndIdIn(current.organizationId(), studentIds).stream()
            .collect(java.util.stream.Collectors.toMap(Student::getId, student -> student));
    response.put("students", tripStudentRows(riders, studentById, routeStopById));
    long completedStops =
        stops.stream().filter(stop -> Set.of("DEPARTED", "SKIPPED").contains(stop.getStatus())).count();
    response.put("progress", Map.of("done", completedStops, "total", stops.size()));
    response.put("stops_total", stops.size());
    response.put("stops_done", completedStops);
    response.put("students_total", riders.size());
    response.put("students_boarded", riders.stream().filter(rider -> rider.getBoardedAt() != null).count());
    response.put("students_absent", riders.stream().filter(rider -> "ABSENT".equals(rider.getStatus())).count());
    response.put("path_geometry", route.getPathGeometry());
  }

  private List<Map<String, Object>> tripStopRows(
      List<TripStop> stops, Map<Integer, RouteStop> routeStopById) {
    return stops.stream()
        .map(
            stop -> {
              Map<String, Object> row = new LinkedHashMap<>();
              row.put("trip_stop_id", stop.getId());
              row.put("stop_id", stop.getStopId());
              row.put("sequence", stop.getSequence());
              RouteStop routeStop = routeStopById.get(stop.getStopId());
              if (routeStop != null) row.putAll(stopView(routeStop));
              row.put("status", stop.getStatus());
              row.put("arrived_at", stop.getArrivedAt());
              row.put("departed_at", stop.getDepartedAt());
              return row;
            })
        .toList();
  }

  private List<Map<String, Object>> tripStudentRows(
      List<TripStudent> riders,
      Map<Integer, Student> studentById,
      Map<Integer, RouteStop> routeStopById) {
    return riders.stream()
        .map(
            rider -> {
              Map<String, Object> row = new LinkedHashMap<>();
              row.put("id", rider.getId());
              row.put("student_id", rider.getStudentId());
              Student student = studentById.get(rider.getStudentId());
              if (student != null) {
                row.putAll(studentView(student));
                row.put("name", (Objects.toString(student.getFirstName(), "") + " "
                    + Objects.toString(student.getLastName(), "")).trim());
              }
              row.put("stop_id", rider.getStopId());
              RouteStop stop = routeStopById.get(rider.getStopId());
              if (stop != null) row.put("stop_name", stop.getName());
              row.put("status", rider.getStatus());
              row.put("boarded_at", rider.getBoardedAt());
              row.put("dropped_at", rider.getDroppedAt());
              return row;
            })
        .toList();
  }

  private Integer parseNumber(Object o) {
    try {
      return o == null ? null : Integer.valueOf(String.valueOf(o));
    } catch (Exception e) {
      throw new IllegalArgumentException("Numeric field expected");
    }
  }


  private boolean bool(Object o) {
    return Boolean.TRUE.equals(o)
        || "true".equalsIgnoreCase(String.valueOf(o))
        || "1".equals(String.valueOf(o));
  }

  private BigDecimal parseDecimal(Object o) {
    try {
      return o == null ? null : new BigDecimal(String.valueOf(o));
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid coordinate");
    }
  }

  private Float floatNum(Object o) {
    try {
      return o == null ? null : Float.valueOf(String.valueOf(o));
    } catch (Exception e) {
      return null;
    }
  }
}
