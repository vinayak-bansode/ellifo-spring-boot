package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Timetable;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.TimetableRepository;
import java.time.*;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TimetableService {
  private final TimetableRepository repository;
  private final CurrentUserService currentUserService;
  private final OrganizationService organizationService;
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final UserService userService;
  private final AcademicYearService academicYearService;
  private final StudentRepository studentRepository;
  private final StudentStandardRepository studentStandardRepository;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> byStandard(String id, Map<String, String> q) {
    Integer org = currentUserService.organizationId(), year = year(q.get("academic_year_id"), org);
    List<Integer> ids = ids(id);
    if (ids.isEmpty()) throw bad("standardId is required");
    String role = currentUserService.role();
    if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role)) {
      var user = currentUserService.requireUser(currentUserService.userId());
      List<com.ellifo.backend.entity.Student> children =
          "STUDENT".equalsIgnoreCase(role)
              ? List.of(
                  studentRepository
                      .findFirstByOrganization_IdAndEmailIgnoreCase(org, user.getEmail())
                      .orElseThrow(
                          () ->
                              new ResponseStatusException(
                                  HttpStatus.FORBIDDEN, "Student profile not found")))
              : studentRepository.findAllByOrganization_IdAndParentEmailIgnoreCase(
                  org, user.getEmail());
      Set<Integer> allowed =
          children.stream()
              .map(
                  s ->
                      studentStandardRepository
                          .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                              s.getId(), org, year)
                          .map(x -> x.getStandard().getId())
                          .orElse(null))
              .filter(Objects::nonNull)
              .collect(java.util.stream.Collectors.toSet());
      ids = ids.stream().filter(allowed::contains).toList();
      if (ids.isEmpty())
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Class is not available to this account");
    }
    ids.forEach(x -> standardService.requireInOrganization(x, org));
    LocalDate date = date(q.get("date"));
    List<Timetable> rows =
        repository.findForStandards(
            org,
            year,
            ids,
            date,
            day(date),
            q.get("kind"),
            date(q.get("from")),
            date(q.get("to")),
            Boolean.parseBoolean(q.getOrDefault("include_cancelled", "false")));
    if (q.get("teacher_ids") != null) {
      Set<Integer> teachers = new HashSet<>(ids(q.get("teacher_ids")));
      rows =
          rows.stream()
              .filter(t -> t.getUser() != null && teachers.contains(t.getUser().getId()))
              .toList();
    }
    rows = hideOverridden(rows, org, date);
    return ApiResponseDto.success(rows.stream().map(this::map).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> byTeacher(String id, Map<String, String> q) {
    Integer org = currentUserService.organizationId(), year = year(q.get("academic_year_id"), org);
    List<Integer> teachers = ids(id);
    if (teachers.isEmpty()) throw bad("teacherId is required");
    teachers.forEach(x -> userService.requireInOrganization(x, org));
    List<Integer> standards =
        q.get("standard_ids") == null ? List.of(-1) : ids(q.get("standard_ids"));
    boolean noStandardFilter = standards.isEmpty() || standards.equals(List.of(-1));
    if (standards.isEmpty()) standards = List.of(-1);
    standards.stream()
        .filter(x -> x > 0)
        .forEach(x -> standardService.requireInOrganization(x, org));
    LocalDate date = date(q.get("date"));
    List<Timetable> rows =
        repository.findForTeachers(
            org,
            year,
            teachers,
            noStandardFilter,
            standards,
            date,
            day(date),
            q.get("kind"),
            date(q.get("from")),
            date(q.get("to")),
            Boolean.parseBoolean(q.getOrDefault("include_cancelled", "false")));
    rows = hideOverridden(rows, org, date);
    return ApiResponseDto.success(rows.stream().map(this::map).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> byStudent(Integer studentId, String dateText) {
    Integer org = currentUserService.organizationId(), year = year(null, org);
    LocalDate date = date(dateText);
    if ("STUDENT".equalsIgnoreCase(currentUserService.role())) {
      var user = currentUserService.requireUser(currentUserService.userId());
      var own =
          studentRepository
              .findFirstByOrganization_IdAndEmailIgnoreCase(org, user.getEmail())
              .orElseThrow(
                  () ->
                      new ResponseStatusException(
                          HttpStatus.FORBIDDEN, "Student profile not found"));
      if (!own.getId().equals(studentId))
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Students can only view their own timetable");
    }
    if ("PARENT".equalsIgnoreCase(currentUserService.role())) {
      var user = currentUserService.requireUser(currentUserService.userId());
      boolean child =
          studentRepository
              .findAllByOrganization_IdAndParentEmailIgnoreCase(org, user.getEmail())
              .stream()
              .anyMatch(s -> s.getId().equals(studentId));
      if (!child)
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Parents can only view their children's timetables");
    }
    if (studentRepository.findByIdAndOrganization_Id(studentId, org).isEmpty())
      throw notFound("Student not found");
    var standardId =
        studentStandardRepository
            .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(studentId, org, year)
            .map(s -> List.of(s.getStandard().getId()))
            .orElse(List.of());
    if (standardId.isEmpty()) return ApiResponseDto.success(List.of());
    return ApiResponseDto.success(
        hideOverridden(
                repository.findForStandards(
                    org, year, standardId, date, day(date), null, null, null, false),
                org,
                date)
            .stream()
            .map(this::map)
            .toList());
  }

  public Integer currentTeacherId() {
    return currentUserService.userId();
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> upsert(Map<String, Object> body) {
    Integer org = currentUserService.organizationId(),
        year =
            year(
                integer(body.get("academic_year_id")) == null
                    ? null
                    : String.valueOf(body.get("academic_year_id")),
                org);
    Integer id = integer(body.get("id"));
    Timetable t =
        id == null
            ? new Timetable()
            : repository
                .findScoped(id, org)
                .orElseThrow(() -> notFound("Timetable entry not found"));
    t.setOrganization(
        currentUserService.requireUser(currentUserService.userId()).getOrganization());
    t.setAcademicYear(
        academicYearService
            .findInOrganization(year, org)
            .orElseThrow(() -> notFound("Academic year not found")));
    Integer standardId = requiredInteger(body, "standard_id");
    t.setStandard(standardService.requireInOrganization(standardId, org));
    Integer subjectId = integer(body.get("subject_id"));
    t.setSubject(subjectId == null ? null : subjectService.requireInOrganization(subjectId, org));
    Integer teacherId = integer(body.get("user_id"));
    t.setUser(teacherId == null ? null : userService.requireInOrganization(teacherId, org));
    t.setSpecificDate(date(body.get("specific_date")));
    t.setDayOfWeek(
        t.getSpecificDate() == null
            ? requiredText(body, "day_of_week").toUpperCase(Locale.ROOT)
            : day(t.getSpecificDate()));
    t.setStartTime(time(requiredText(body, "start_time")));
    t.setEndTime(time(requiredText(body, "end_time")));
    if (!t.getEndTime().isAfter(t.getStartTime())) throw bad("end_time must be after start_time");
    t.setPeriodName(text(body.get("period_name")));
    t.setType(
        text(body.get("type")) == null
            ? "LECTURE"
            : text(body.get("type")).toUpperCase(Locale.ROOT));
    t.setRoomInfo(text(body.get("room_info")));
    t.setActive(
        body.get("is_active") == null
            || Boolean.parseBoolean(String.valueOf(body.get("is_active"))));
    t.setCancelled(Boolean.parseBoolean(String.valueOf(body.getOrDefault("is_cancelled", false))));
    Integer overrideId = integer(body.get("override_of_id"));
    if (overrideId != null) {
      Timetable weekly =
          repository
              .findScoped(overrideId, org)
              .orElseThrow(() -> notFound("Weekly period not found"));
      if (weekly.getSpecificDate() != null) throw bad("Override source must be a weekly period");
      LocalDate overrideDate = date(body.get("override_date"));
      if (overrideDate == null) overrideDate = t.getSpecificDate();
      if (overrideDate == null) throw bad("override_date is required");
      t.setOverrideOf(weekly);
      t.setOverrideDate(overrideDate);
      if (id == null) {
        var existing = repository.findOverride(org, overrideId, overrideDate);
        if (existing.isPresent()) {
          id = existing.get().getId();
          t.setId(id);
          t.setCreatedAt(existing.get().getCreatedAt());
        }
      }
      if (t.getSpecificDate() == null) t.setSpecificDate(overrideDate);
      t.setDayOfWeek(day(t.getSpecificDate()));
    } else {
      t.setOverrideOf(null);
      t.setOverrideDate(null);
      t.setCancelled(false);
    }
    if (t.getUser() != null && !t.getUser().isActive())
      throw bad("This teacher has exited and cannot be scheduled");
    Instant now = Instant.now();
    if (t.getCreatedAt() == null) t.setCreatedAt(now);
    t.setUpdatedAt(now);
    if (!Boolean.parseBoolean(String.valueOf(body.getOrDefault("allow_conflict", false)))
        && !t.isCancelled()) {
      Set<Integer> replaced = new HashSet<>();
      if (t.getSpecificDate() != null)
        repository
            .findScheduleCandidates(
                org, year, t.getSpecificDate(), LocalDate.now(), t.getDayOfWeek(), -1)
            .stream()
            .filter(
                x -> x.getOverrideOf() != null && t.getSpecificDate().equals(x.getOverrideDate()))
            .forEach(x -> replaced.add(x.getOverrideOf().getId()));
      boolean conflict =
          repository
              .findScheduleCandidates(
                  org,
                  year,
                  t.getSpecificDate(),
                  LocalDate.now(),
                  t.getDayOfWeek(),
                  id == null ? -1 : id)
              .stream()
              .filter(
                  x ->
                      !replaced.contains(x.getId())
                          && (t.getOverrideOf() == null
                              || !t.getOverrideOf().getId().equals(x.getId())))
              .filter(
                  x ->
                      x.getStartTime().isBefore(t.getEndTime())
                          && x.getEndTime().isAfter(t.getStartTime()))
              .anyMatch(
                  x ->
                      x.getStandard().getId().equals(standardId)
                          || (t.getUser() != null
                              && x.getUser() != null
                              && x.getUser().getId().equals(t.getUser().getId()))
                          || (t.getRoomInfo() != null
                              && !t.getRoomInfo().isBlank()
                              && t.getRoomInfo()
                                  .equalsIgnoreCase(Objects.toString(x.getRoomInfo(), ""))));
      if (conflict)
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Class, teacher, or room already has a period at this time");
    }
    return ApiResponseDto.success("Timetable entry saved successfully", map(repository.save(t)));
  }

  @Transactional
  public ApiResponseDto<List<Map<String, Object>>> bulk(Map<String, Object> body) {
    Integer standardId = requiredInteger(body, "standard_id");
    Object raw = body.get("entries");
    if (!(raw instanceof List<?> entries)) throw bad("standard_id and entries are required");
    List<Map<String, Object>> saved = new ArrayList<>(), failed = new ArrayList<>();
    for (Object e : entries) {
      try {
        if (!(e instanceof Map<?, ?> map)) throw bad("Each entry must be an object");
        Map<String, Object> row = new LinkedHashMap<>();
        map.forEach((k, v) -> row.put(String.valueOf(k), v));
        row.put("standard_id", standardId);
        if (body.get("academic_year_id") != null)
          row.put("academic_year_id", body.get("academic_year_id"));
        saved.add(upsert(row).data());
      } catch (RuntimeException ex) {
        if (!Boolean.parseBoolean(String.valueOf(body.getOrDefault("continue_on_error", false))))
          throw ex;
        failed.add(Map.of("message", Objects.toString(ex.getMessage(), "Could not save entry")));
      }
    }
    return ApiResponseDto.success(
            failed.isEmpty()
                ? "Timetable updated successfully"
                : "Some timetable periods could not be saved",
            saved)
        .withExtra("count", saved.size())
        .withExtra("failed", failed);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> copyWeek(Map<String, Object> body) {
    LocalDate from = date(body.get("from_date")), to = date(body.get("to_date"));
    if (from == null || to == null) throw bad("from_date and to_date are required");
    long offset = ChronoUnit.DAYS.between(from, to);
    if (offset == 0) throw bad("Choose a different week to copy into");
    Integer org = currentUserService.organizationId(), year = year(null, org);
    List<Integer> standards = ids(body.get("standard_ids"));
    List<Timetable> source =
        repository
            .findAllByOrganization_IdAndAcademicYear_IdAndSpecificDateBetween(
                org, year, from, from.plusDays(6))
            .stream()
            .filter(Timetable::isActive)
            .filter(t -> t.getSpecificDate() != null)
            .filter(t -> standards.isEmpty() || standards.contains(t.getStandard().getId()))
            .filter(
                t ->
                    ids(body.get("teacher_ids")).isEmpty()
                        || t.getUser() != null
                            && ids(body.get("teacher_ids")).contains(t.getUser().getId()))
            .toList();
    List<Map<String, Object>> created = new ArrayList<>(), skipped = new ArrayList<>();
    for (Timetable t : source) {
      Map<String, Object> row = map(t);
      row.remove("id");
      LocalDate targetDate = t.getSpecificDate().plusDays(offset);
      row.put("specific_date", targetDate.toString());
      row.put(
          "override_date",
          t.getOverrideDate() == null ? null : t.getOverrideDate().plusDays(offset).toString());
      try {
        created.add(upsert(row).data());
      } catch (RuntimeException ex) {
        Map<String, Object> failure = new LinkedHashMap<>();
        failure.put("source_id", t.getId());
        failure.put("specific_date", targetDate);
        failure.put("message", Objects.toString(ex.getMessage(), "Conflict"));
        skipped.add(failure);
      }
    }
    Map<String, Object> result =
        Map.of("created", created, "skipped", skipped, "source_count", source.size());
    return ApiResponseDto.success(
        "Copied "
            + created.size()
            + " of "
            + source.size()
            + " lectures"
            + (skipped.isEmpty() ? "" : ", " + skipped.size() + " skipped (clash)"),
        result);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> delete(Integer id) {
    Integer org = currentUserService.organizationId();
    Timetable t =
        repository.findScoped(id, org).orElseThrow(() -> notFound("Timetable entry not found"));
    repository.delete(t);
    return ApiResponseDto.success("Timetable entry deleted successfully", Map.of("id", id));
  }

  private Map<String, Object> map(Timetable t) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", t.getId());
    m.put("organization_id", t.getOrganization().getId());
    m.put("academic_year_id", t.getAcademicYear().getId());
    m.put("standard_id", t.getStandard().getId());
    m.put("subject_id", t.getSubject() == null ? null : t.getSubject().getId());
    m.put("user_id", t.getUser() == null ? null : t.getUser().getId());
    m.put("specific_date", t.getSpecificDate());
    m.put("day_of_week", t.getDayOfWeek());
    m.put("start_time", t.getStartTime());
    m.put("end_time", t.getEndTime());
    m.put("period_name", t.getPeriodName());
    m.put("type", t.getType());
    m.put("room_info", t.getRoomInfo());
    m.put("is_active", t.isActive());
    m.put("override_of_id", t.getOverrideOf() == null ? null : t.getOverrideOf().getId());
    m.put("override_date", t.getOverrideDate());
    m.put("is_cancelled", t.isCancelled());
    Map<String, Object> standard = new LinkedHashMap<>();
    standard.put("id", t.getStandard().getId());
    standard.put("class_name", t.getStandard().getClassName());
    standard.put("section", t.getStandard().getSection());
    m.put("Standard", standard);
    if (t.getSubject() != null)
      m.put("Subject", Map.of("id", t.getSubject().getId(), "name", t.getSubject().getName()));
    if (t.getUser() != null) {
      Map<String, Object> user = new LinkedHashMap<>();
      user.put("id", t.getUser().getId());
      user.put("first_name", t.getUser().getFirstName());
      user.put("last_name", t.getUser().getLastName());
      m.put("User", user);
    }
    return m;
  }

  private List<Timetable> hideOverridden(List<Timetable> rows, Integer org, LocalDate date) {
    if (date == null) return rows;
    Set<Integer> replaced = new HashSet<>(repository.findReplacedWeeklyIds(org, date));
    if (replaced.isEmpty()) return rows;
    return rows.stream()
        .filter(t -> t.getSpecificDate() != null || !replaced.contains(t.getId()))
        .toList();
  }

  private Integer year(String value, Integer org) {
    Integer id = value == null ? organizationService.currentAcademicYearId(org) : integer(value);
    if (id == null) throw bad("Current academic year is not configured");
    return id;
  }

  private String day(LocalDate date) {
    return date == null
        ? null
        : date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ROOT).toUpperCase(Locale.ROOT);
  }

  private LocalDate date(Object value) {
    if (value == null || String.valueOf(value).isBlank()) return null;
    try {
      return LocalDate.parse(String.valueOf(value));
    } catch (Exception e) {
      throw bad("Dates must use yyyy-MM-dd format");
    }
  }

  private LocalTime time(String value) {
    try {
      return LocalTime.parse(value.length() == 5 ? value + ":00" : value);
    } catch (Exception e) {
      throw bad("Times must use HH:mm or HH:mm:ss format");
    }
  }

  private List<Integer> ids(Object value) {
    if (value == null) return List.of();
    List<String> parts = new ArrayList<>();
    if (value instanceof Collection<?> c) c.forEach(v -> parts.add(String.valueOf(v)));
    else parts.addAll(Arrays.asList(String.valueOf(value).split(",")));
    List<Integer> out = new ArrayList<>();
    for (String part : parts)
      try {
        int id = Integer.parseInt(part.trim());
        if (id > 0) out.add(id);
      } catch (Exception ignored) {
      }
    return out;
  }

  private Integer integer(Object value) {
    try {
      return value == null ? null : Integer.valueOf(String.valueOf(value));
    } catch (Exception e) {
      return null;
    }
  }

  private Integer requiredInteger(Map<String, Object> m, String k) {
    Integer x = integer(m.get(k));
    if (x == null) throw bad(k + " is required");
    return x;
  }

  private String requiredText(Map<String, Object> m, String k) {
    String x = text(m.get(k));
    if (x == null) throw bad(k + " is required");
    return x;
  }

  private String text(Object v) {
    return v == null || String.valueOf(v).isBlank() ? null : String.valueOf(v).trim();
  }

  private ResponseStatusException bad(String m) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
  }

  private ResponseStatusException notFound(String m) {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, m);
  }
}
