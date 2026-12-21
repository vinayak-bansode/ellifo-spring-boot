package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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

  public ApiResponseDto<?> geocode(Map<String, String> q) {
    String text = q.getOrDefault("q", "").trim();
    if (text.isEmpty()) return ApiResponseDto.success(List.of());
    String uri =
        UriComponentsBuilder.fromUriString("https://nominatim.openstreetmap.org/search")
            .queryParam("format", "jsonv2")
            .queryParam("limit", 8)
            .queryParam("q", text)
            .build()
            .encode()
            .toUriString();
    List<Map<String, Object>> raw =
        RestClient.create()
            .get()
            .uri(uri)
            .header("User-Agent", "Ellifo-School-ERP/1.0")
            .retrieve()
            .body(new org.springframework.core.ParameterizedTypeReference<>() {});
    return ApiResponseDto.success(raw == null ? List.of() : raw);
  }

  public ApiResponseDto<?> placeDetails(Map<String, String> q) {
    if (q.get("place_id") == null || q.get("place_id").isBlank())
      throw new IllegalArgumentException("place_id is required");
    if (mapsApiKey == null || mapsApiKey.isBlank())
      throw new IllegalArgumentException("Place details need Google Maps on the server");
    Map<?, ?> out =
        RestClient.create()
            .get()
            .uri("https://places.googleapis.com/v1/places/" + q.get("place_id"))
            .header("X-Goog-Api-Key", mapsApiKey)
            .header("X-Goog-FieldMask", "id,displayName,formattedAddress,location")
            .retrieve()
            .body(Map.class);
    return ApiResponseDto.success(out);
  }

  public ApiResponseDto<?> previewPath(Map<String, Object> b) {
    List<?> points = b.get("points") instanceof List<?> p ? p : List.of();
    List<double[]> clean = new ArrayList<>();
    for (Object o : points)
      if (o instanceof Map<?, ?> p) {
        Object la = p.containsKey("latitude") ? p.get("latitude") : p.get("lat"),
            lo = p.containsKey("longitude") ? p.get("longitude") : p.get("lng");
        try {
          double lat = Double.parseDouble(String.valueOf(la)),
              lng = Double.parseDouble(String.valueOf(lo));
          if (Math.abs(lat) <= 90 && Math.abs(lng) <= 180 && !(lat == 0 && lng == 0))
            clean.add(new double[] {lat, lng});
        } catch (Exception ignored) {
        }
      }
    if (clean.size() < 2)
      return ApiResponseDto.success(
          Map.of(
              "geometry",
              clean.stream().map(x -> List.of(x[0], x[1])).toList(),
              "distance_m",
              0,
              "duration_s",
              0,
              "legs",
              List.of(),
              "source",
              "none"));
    String coords =
        clean.stream()
            .map(p -> p[1] + "," + p[0])
            .collect(java.util.stream.Collectors.joining(";"));
    Map<?, ?> body =
        RestClient.create()
            .get()
            .uri(
                "https://router.project-osrm.org/route/v1/driving/"
                    + coords
                    + "?overview=full&geometries=geojson&steps=false")
            .header("User-Agent", "Ellifo-School-ERP/1.0")
            .retrieve()
            .body(Map.class);
    Map<?, ?> route = (Map<?, ?>) ((List<?>) body.get("routes")).get(0);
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
            .map(this::userView)
            .toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> vehicles(Map<String, String> q) {
    String search = q.getOrDefault("search", "").toLowerCase();
    List<Map<String, Object>> out =
        vehicles.findAllByOrganizationId(current.organizationId()).stream()
            .filter(
                v ->
                    !q.containsKey("is_active")
                        || Boolean.toString(v.isActive()).equalsIgnoreCase(q.get("is_active")))
            .filter(
                v ->
                    (v.getVehicleNumber() + " " + Objects.toString(v.getName(), ""))
                        .toLowerCase()
                        .contains(search))
            .map(this::vehicleView)
            .toList();
    return ApiResponseDto.success(out);
  }

  @Transactional
  public ApiResponseDto<?> saveVehicle(Integer id, Map<String, Object> b) {
    Vehicle v =
        id == null
            ? new Vehicle()
            : vehicles
                .findByIdAndOrganizationId(id, current.organizationId())
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found"));
    v.setOrganizationId(current.organizationId());
    if (b.get("vehicle_number") != null) v.setVehicleNumber(str(b.get("vehicle_number")));
    if (v.getVehicleNumber() == null || v.getVehicleNumber().isBlank())
      throw new IllegalArgumentException("Vehicle number is required");
    if (b.containsKey("name")) v.setName(str(b.get("name")));
    if (b.get("vehicle_type") != null) v.setVehicleType(str(b.get("vehicle_type")));
    if (b.get("capacity") != null) v.setCapacity(num(b.get("capacity")));
    if (b.containsKey("driver_id")) v.setDriverId(num(b.get("driver_id")));
    if (b.containsKey("helper_name")) v.setHelperName(str(b.get("helper_name")));
    if (b.containsKey("helper_phone")) v.setHelperPhone(str(b.get("helper_phone")));
    if (b.containsKey("is_active")) v.setActive(bool(b.get("is_active")));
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
  public ApiResponseDto<?> routes(Map<String, String> q) {
    String search = q.getOrDefault("search", "").toLowerCase();
    return ApiResponseDto.success(
        routes.findAllByOrganizationId(current.organizationId()).stream()
            .filter(
                r ->
                    !q.containsKey("is_active")
                        || Boolean.toString(r.isActive()).equalsIgnoreCase(q.get("is_active")))
            .filter(
                r ->
                    (r.getName() + " " + Objects.toString(r.getCode(), ""))
                        .toLowerCase()
                        .contains(search))
            .map(r -> routeView(r, true))
            .toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> route(Integer id) {
    return ApiResponseDto.success(routeView(routeEntity(id), true));
  }

  @Transactional
  public ApiResponseDto<?> saveRoute(Integer id, Map<String, Object> b) {
    TransportRoute r = id == null ? new TransportRoute() : routeEntity(id);
    r.setOrganizationId(current.organizationId());
    if (b.get("name") != null) r.setName(str(b.get("name")));
    if (r.getName() == null || r.getName().isBlank())
      throw new IllegalArgumentException("Route name is required");
    if (b.containsKey("code")) r.setCode(str(b.get("code")));
    if (b.containsKey("description")) r.setDescription(str(b.get("description")));
    if (b.containsKey("vehicle_id")) r.setVehicleId(num(b.get("vehicle_id")));
    if (b.containsKey("driver_id")) r.setDriverId(num(b.get("driver_id")));
    if (b.containsKey("is_active")) r.setActive(bool(b.get("is_active")));
    routes.save(r);
    if (b.get("stops") instanceof List<?> list) {
      routeStops.deleteAll(
          routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(
              current.organizationId(), r.getId()));
      for (int i = 0; i < list.size(); i++) {
        if (!(list.get(i) instanceof Map<?, ?> x)) continue;
        RouteStop s = new RouteStop();
        s.setOrganizationId(current.organizationId());
        s.setRouteId(r.getId());
        s.setName(str(x.get("name")));
        s.setLandmark(str(x.get("landmark")));
        s.setLatitude(decimal(x.get("latitude")));
        s.setLongitude(decimal(x.get("longitude")));
        s.setSequence(x.get("sequence") == null ? i : num(x.get("sequence")));
        s.setSchool(bool(x.get("is_school")));
        s.setPickupTime(str(x.get("pickup_time")));
        s.setDropTime(str(x.get("drop_time")));
        routeStops.save(s);
      }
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
  public ApiResponseDto<?> assignments(Map<String, String> q) {
    int org = current.organizationId(),
        page = bounded(q.get("page"), 1, 1, 100000),
        limit = bounded(q.get("limit"), 50, 1, 500);
    String search = q.getOrDefault("search", "").toLowerCase(Locale.ROOT);
    List<Map<String, Object>> all =
        assignments.findAllByOrganizationId(org).stream()
            .filter(StudentTransport::isActive)
            .filter(
                a ->
                    q.get("route_id") == null
                        || Objects.equals(a.getRouteId(), num(q.get("route_id"))))
            .filter(
                a ->
                    q.get("stop_id") == null
                        || Objects.equals(a.getStopId(), num(q.get("stop_id"))))
            .filter(
                a -> {
                  Student s =
                      students.findByIdAndOrganization_Id(a.getStudentId(), org).orElse(null);
                  return s != null
                      && (search.isBlank()
                          || (s.getFirstName()
                                  + " "
                                  + s.getLastName()
                                  + " "
                                  + Objects.toString(s.getAdmissionNumber(), "")
                                  + " "
                                  + Objects.toString(s.getRollNumber(), ""))
                              .toLowerCase(Locale.ROOT)
                              .contains(search));
                })
            .sorted(
                Comparator.comparing(
                    a ->
                        students
                            .findByIdAndOrganization_Id(a.getStudentId(), org)
                            .map(Student::getFirstName)
                            .orElse(""),
                    String.CASE_INSENSITIVE_ORDER))
            .map(this::assignmentView)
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
  public ApiResponseDto<?> assign(Map<String, Object> b) {
    Object raw = b.get("student_ids");
    List<?> ids =
        raw instanceof List<?> list
            ? list
            : b.get("student_id") == null ? List.of() : List.of(b.get("student_id"));
    int route = num(b.get("route_id")), stop = num(b.get("stop_id"));
    routeEntity(route);
    List<Map<String, Object>> saved = new ArrayList<>();
    for (Object x : ids) {
      int sid = num(x);
      students
          .findByIdAndOrganization_Id(sid, current.organizationId())
          .orElseThrow(() -> new IllegalArgumentException("Student not found"));
      StudentTransport a =
          assignments
              .findByStudentIdAndOrganizationId(sid, current.organizationId())
              .orElseGet(StudentTransport::new);
      a.setOrganizationId(current.organizationId());
      a.setStudentId(sid);
      a.setRouteId(route);
      a.setStopId(stop);
      a.setTripType(str(b.getOrDefault("trip_type", "BOTH")));
      a.setActive(true);
      assignments.save(a);
      saved.add(assignmentView(a));
    }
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
  public ApiResponseDto<?> searchStudents(Map<String, String> q) {
    String search = q.getOrDefault("search", "").toLowerCase(Locale.ROOT);
    int limit = bounded(q.get("limit"), 50, 1, 200), org = current.organizationId();
    return ApiResponseDto.success(
        students.findAllByOrganization_IdAndStatusIgnoreCase(org, "ACTIVE").stream()
            .filter(
                s ->
                    (s.getFirstName()
                            + " "
                            + s.getLastName()
                            + " "
                            + Objects.toString(s.getAdmissionNumber(), "")
                            + " "
                            + Objects.toString(s.getRollNumber(), "")
                            + " "
                            + Objects.toString(s.getClassName(), ""))
                        .toLowerCase(Locale.ROOT)
                        .contains(search))
            .filter(
                s ->
                    !"true".equalsIgnoreCase(q.get("unassigned"))
                        || assignments
                            .findByStudentIdAndOrganizationId(s.getId(), org)
                            .filter(StudentTransport::isActive)
                            .isEmpty())
            .limit(limit)
            .map(
                s -> {
                  Map<String, Object> row = studentView(s);
                  assignments
                      .findByStudentIdAndOrganizationId(s.getId(), org)
                      .filter(StudentTransport::isActive)
                      .ifPresent(
                          a -> {
                            RouteStop stop =
                                routeStops
                                    .findAllByOrganizationIdAndRouteIdOrderBySequence(
                                        org, a.getRouteId())
                                    .stream()
                                    .filter(x -> x.getId().equals(a.getStopId()))
                                    .findFirst()
                                    .orElse(null);
                            Map<String, Object> info = new LinkedHashMap<>();
                            info.put("id", a.getId());
                            info.put("route_id", a.getRouteId());
                            info.put(
                                "route_name",
                                routes
                                    .findByIdAndOrganizationId(a.getRouteId(), org)
                                    .map(TransportRoute::getName)
                                    .orElse(null));
                            info.put("stop_id", a.getStopId());
                            info.put("stop_name", stop == null ? null : stop.getName());
                            info.put("trip_type", a.getTripType());
                            row.put("assignment", info);
                          });
                  return row;
                })
            .toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> trips(Map<String, String> q) {
    int org = current.organizationId(),
        page = bounded(q.get("page"), 1, 1, 100000),
        limit = bounded(q.get("limit"), 20, 1, 100);
    LocalDate from =
        q.get("date") != null
            ? LocalDate.parse(q.get("date"))
            : q.get("from") != null ? LocalDate.parse(q.get("from")) : null;
    LocalDate to =
        q.get("date") != null
            ? LocalDate.parse(q.get("date"))
            : q.get("to") != null ? LocalDate.parse(q.get("to")) : null;
    List<TransportTrip> all =
        trips.findAll().stream()
            .filter(t -> Objects.equals(t.getOrganizationId(), org))
            .filter(t -> from == null || !t.getTripDate().isBefore(from))
            .filter(t -> to == null || !t.getTripDate().isAfter(to))
            .filter(
                t ->
                    q.get("status") == null
                        || "ALL".equalsIgnoreCase(q.get("status"))
                        || q.get("status").equalsIgnoreCase(t.getStatus()))
            .filter(
                t ->
                    q.get("route_id") == null
                        || Objects.equals(t.getRouteId(), num(q.get("route_id"))))
            .filter(
                t ->
                    q.get("trip_type") == null
                        || "ALL".equalsIgnoreCase(q.get("trip_type"))
                        || q.get("trip_type").equalsIgnoreCase(t.getTripType()))
            .filter(t -> staffCanView() || Objects.equals(t.getDriverId(), current.userId()))
            .sorted(
                Comparator.comparing(TransportTrip::getTripDate)
                    .reversed()
                    .thenComparing(
                        TransportTrip::getStartedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
    int total = all.size(),
        start = Math.min((page - 1) * limit, total),
        end = Math.min(start + limit, total);
    return ApiResponseDto.success(
            all.subList(start, end).stream().map(t -> tripView(t, true)).toList())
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

  private int bounded(String raw, int fallback, int min, int max) {
    try {
      return Math.max(min, Math.min(max, Integer.parseInt(raw)));
    } catch (Exception e) {
      return fallback;
    }
  }

  @Transactional
  public ApiResponseDto<?> startTrip(Map<String, Object> b) {
    int rid = num(b.get("route_id"));
    TransportRoute r = routeEntity(rid);
    if (!staffCanView() && !Objects.equals(r.getDriverId(), current.userId()))
      throw new org.springframework.security.access.AccessDeniedException("Access denied");
    TransportTrip t = new TransportTrip();
    t.setOrganizationId(current.organizationId());
    t.setRouteId(rid);
    t.setVehicleId(r.getVehicleId());
    t.setDriverId(r.getDriverId());
    t.setTripType(str(b.getOrDefault("trip_type", "PICKUP")));
    t.setTripDate(LocalDate.now());
    t.setStartedAt(Instant.now());
    t.setStartedBy(current.userId());
    t.setStatus("IN_PROGRESS");
    trips.save(t);
    List<RouteStop> stops =
        routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(current.organizationId(), rid);
    for (RouteStop s : stops) {
      TripStop ts = new TripStop();
      ts.setTripId(t.getId());
      ts.setStopId(s.getId());
      ts.setSequence(s.getSequence());
      tripStops.save(ts);
    }
    for (StudentTransport a : assignments.findAllByOrganizationId(current.organizationId()))
      if (a.isActive() && a.getRouteId().equals(rid)) {
        TripStudent ts = new TripStudent();
        ts.setTripId(t.getId());
        ts.setStudentId(a.getStudentId());
        ts.setStopId(a.getStopId());
        tripStudents.save(ts);
      }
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
  public ApiResponseDto<?> location(Integer id, Map<String, Object> b) {
    TransportTrip t = operableTrip(id);
    TripLocation l = new TripLocation();
    l.setTripId(id);
    l.setLatitude(decimal(b.get("latitude")));
    l.setLongitude(decimal(b.get("longitude")));
    l.setSpeed(floatNum(b.get("speed")));
    l.setHeading(floatNum(b.get("heading")));
    l.setAccuracy(floatNum(b.get("accuracy")));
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
  public ApiResponseDto<?> markStudent(Integer id, Integer studentId, Map<String, Object> b) {
    operableTrip(id);
    TripStudent s =
        tripStudents.findAllForOrganization(id, current.organizationId()).stream()
            .filter(x -> x.getStudentId().equals(studentId))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Trip student not found"));
    String status = str(b.get("status")).toUpperCase(Locale.ROOT);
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

  public ApiResponseDto<?> family() {
    User u = current.requireUser(current.userId());
    if (!Set.of("STUDENT", "PARENT").contains(current.role()))
      throw new org.springframework.security.access.AccessDeniedException(
          "Only students and parents have this view");
    List<Student> kids =
        "STUDENT".equals(current.role())
            ? students
                .findFirstByOrganization_IdAndEmailIgnoreCase(
                    current.organizationId(), u.getEmail())
                .map(List::of)
                .orElse(List.of())
            : students.findAllByOrganization_IdAndParentEmailIgnoreCase(
                current.organizationId(), u.getEmail());
    List<StudentTransport> all = assignments.findAllByOrganizationId(current.organizationId());
    List<Map<String, Object>> children = new ArrayList<>();
    for (Student st : kids) {
      StudentTransport a =
          all.stream()
              .filter(x -> x.getStudentId().equals(st.getId()) && x.isActive())
              .findFirst()
              .orElse(null);
      Map<String, Object> child = new LinkedHashMap<>();
      child.put("student", studentView(st));
      child.put("assigned", a != null);
      if (a != null) {
        TransportRoute route =
            routes.findByIdAndOrganizationId(a.getRouteId(), current.organizationId()).orElse(null);
        RouteStop stop =
            routeStops
                .findAllByOrganizationIdAndRouteIdOrderBySequence(
                    current.organizationId(), a.getRouteId())
                .stream()
                .filter(x -> x.getId().equals(a.getStopId()))
                .findFirst()
                .orElse(null);
        child.put("trip_type", a.getTripType());
        child.put("route", route == null ? null : routeView(route, true));
        child.put("stop", stop == null ? null : stopView(stop));
        child.put(
            "vehicle",
            route == null || route.getVehicleId() == null
                ? null
                : vehicles
                    .findByIdAndOrganizationId(route.getVehicleId(), current.organizationId())
                    .map(this::vehicleView)
                    .orElse(null));
        child.put(
            "driver",
            route == null || route.getDriverId() == null
                ? null
                : users
                    .findByIdAndOrganization_Id(route.getDriverId(), current.organizationId())
                    .map(this::userView)
                    .orElse(null));
        List<TransportTrip> todays =
            trips
                .findAllByOrganizationIdAndTripDate(current.organizationId(), LocalDate.now())
                .stream()
                .filter(t -> t.getRouteId().equals(a.getRouteId()))
                .toList();
        TransportTrip live =
            todays.stream()
                .filter(t -> "IN_PROGRESS".equals(t.getStatus()))
                .findFirst()
                .orElse(null);
        child.put("live_trip", live == null ? null : tripView(live, false));
        child.put(
            "today_trips",
            todays.stream()
                .map(
                    t -> {
                      Map<String, Object> m = new LinkedHashMap<>();
                      m.put("id", t.getId());
                      m.put("trip_type", t.getTripType());
                      m.put("status", t.getStatus());
                      m.put("started_at", t.getStartedAt());
                      m.put("ended_at", t.getEndedAt());
                      return m;
                    })
                .toList());
      }
      children.add(child);
    }
    return ApiResponseDto.success(Map.of("children", children));
  }

  public ApiResponseDto<?> driverToday() {
    return ApiResponseDto.success(
        trips.findAllByOrganizationIdAndTripDate(current.organizationId(), LocalDate.now()).stream()
            .filter(t -> Objects.equals(t.getDriverId(), current.userId()))
            .map(t -> tripView(t, true))
            .toList());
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
    if (withStops)
      m.put(
          "stops",
          routeStops
              .findAllByOrganizationIdAndRouteIdOrderBySequence(r.getOrganizationId(), r.getId())
              .stream()
              .map(this::stopView)
              .toList());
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
    Map<String, Object> m = new LinkedHashMap<>();
    TransportRoute route = routeEntity(t.getRouteId());
    List<TripStop> ts = tripStops.findAllForOrganization(t.getId(), t.getOrganizationId());
    List<TripStudent> riders =
        tripStudents.findAllForOrganization(t.getId(), t.getOrganizationId());
    m.put("id", t.getId());
    m.put("organization_id", t.getOrganizationId());
    m.put("route_id", t.getRouteId());
    m.put("route_name", route.getName());
    m.put("route_code", route.getCode());
    m.put("vehicle_id", t.getVehicleId());
    m.put("driver_id", t.getDriverId());
    m.put("trip_type", t.getTripType());
    m.put("trip_date", t.getTripDate());
    m.put("status", t.getStatus());
    m.put("started_at", t.getStartedAt());
    m.put("ended_at", t.getEndedAt());
    m.put("distance_travelled_m", t.getDistanceTravelledMeters());
    m.put("current_latitude", t.getCurrentLatitude());
    m.put("current_longitude", t.getCurrentLongitude());
    m.put("last_location_at", t.getLastLocationAt());
    m.put("route", routeView(route, true));
    if (t.getVehicleId() != null)
      vehicles
          .findByIdAndOrganizationId(t.getVehicleId(), t.getOrganizationId())
          .ifPresent(v -> m.put("vehicle", vehicleView(v)));
    if (t.getDriverId() != null)
      users
          .findByIdAndOrganization_Id(t.getDriverId(), t.getOrganizationId())
          .ifPresent(u -> m.put("driver", userView(u)));
    List<Map<String, Object>> stopRows =
        ts.stream()
            .map(
                x -> {
                  Map<String, Object> row = new LinkedHashMap<>();
                  row.put("id", x.getId());
                  row.put("stop_id", x.getStopId());
                  row.put("sequence", x.getSequence());
                  row.put("status", x.getStatus());
                  row.put("arrived_at", x.getArrivedAt());
                  row.put("departed_at", x.getDepartedAt());
                  return row;
                })
            .toList();
    m.put("stops", stopRows);
    List<Map<String, Object>> studentRows =
        riders.stream()
            .map(
                x -> {
                  Map<String, Object> row = new LinkedHashMap<>();
                  row.put("id", x.getId());
                  row.put("student_id", x.getStudentId());
                  row.put("stop_id", x.getStopId());
                  row.put("status", x.getStatus());
                  row.put("boarded_at", x.getBoardedAt());
                  row.put("dropped_at", x.getDroppedAt());
                  return row;
                })
            .toList();
    m.put("students", studentRows);
    long done =
        ts.stream().filter(x -> Set.of("DEPARTED", "SKIPPED").contains(x.getStatus())).count();
    m.put("progress", Map.of("done", done, "total", ts.size()));
    m.put("stops_total", ts.size());
    m.put("stops_done", done);
    m.put("students_total", riders.size());
    m.put("students_boarded", riders.stream().filter(x -> x.getBoardedAt() != null).count());
    m.put("students_absent", riders.stream().filter(x -> "ABSENT".equals(x.getStatus())).count());
    m.put("path_geometry", route.getPathGeometry());
    if (trail)
      m.put(
          "trail",
          locations.findAllForOrganization(t.getId(), t.getOrganizationId()).stream()
              .map(l -> List.of(l.getLatitude().doubleValue(), l.getLongitude().doubleValue()))
              .toList());
    return m;
  }

  private Integer num(Object o) {
    try {
      return o == null ? null : Integer.valueOf(String.valueOf(o));
    } catch (Exception e) {
      throw new IllegalArgumentException("Numeric field expected");
    }
  }

  private String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private boolean bool(Object o) {
    return Boolean.TRUE.equals(o)
        || "true".equalsIgnoreCase(String.valueOf(o))
        || "1".equals(String.valueOf(o));
  }

  private BigDecimal decimal(Object o) {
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
