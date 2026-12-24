package com.ellifo.backend.service;

import static com.ellifo.backend.exception.ApiErrors.*;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TimetableEntryRequestDto;
import com.ellifo.backend.dto.TimetableBulkRequestDto;
import com.ellifo.backend.dto.TimetableCopyWeekRequestDto;
import com.ellifo.backend.dto.TimetableCopyWeekResponseDto;
import com.ellifo.backend.dto.TimetableResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.dto.TimetableBulkFailureDto;
import com.ellifo.backend.constants.TimetableDay;
import com.ellifo.backend.constants.TimetablePeriodType;
import com.ellifo.backend.entity.Timetable;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.constants.TimetableDay;
import jakarta.persistence.EntityManager;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.TimetableRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import java.time.*;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TimetableService {
  private final TimetableRepository repository;
  private final CurrentUserService currentUserService;
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final UserService userService;
  private final AcademicYearService academicYearService;
  private final EntityManager entityManager;
  private final StudentRepository studentRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final StandardRepository standardRepository;
  private final SubjectRepository subjectRepository;
  private final UserRepository userRepository;
  private final OrganizationConfigurationRepository organizationConfigurationRepository;
  private final TeacherStandardSubjectRepository teacherAssignments;
  private final PermissionEvaluator permissionEvaluator;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<TimetableResponseDto>> byStandard(
      List<Integer> ids, com.ellifo.backend.dto.TimetableQueryDto q) {
    Integer org = currentUserService.organizationId(), year = q.academicYearId();
    String role = currentUserService.role();
    if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role)) {
      var user = currentUserService.requireUser(currentUserService.userId());
      List<com.ellifo.backend.entity.Student> children = "STUDENT".equalsIgnoreCase(role)
          ? List.of(
              studentRepository
                  .findFirstByOrganization_IdAndEmailIgnoreCase(org, user.getEmail())
                  .orElseThrow(
                      () -> new ResponseStatusException(
                          HttpStatus.FORBIDDEN, "Student profile not found")))
          : studentRepository.findAllByOrganization_IdAndParentEmailIgnoreCase(
              org, user.getEmail());
      Set<Integer> childIds = children.stream().map(com.ellifo.backend.entity.Student::getId)
          .collect(java.util.stream.Collectors.toSet());
      Set<Integer> allowed = studentStandardRepository
          .findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(
              List.copyOf(childIds), org, year)
          .stream()
          .map(enrollment -> enrollment.getStandard().getId())
          .collect(java.util.stream.Collectors.toSet());
      ids = ids.stream().filter(allowed::contains).toList();
      if (ids.isEmpty())
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Class is not available to this account");
    }
    LocalDate date = parseDate(q.date());
    List<Timetable> rows = repository.findForStandards(
        org,
        year,
        ids,
        date,
        day(date),
        q.kind(), parseDate(q.from()), parseDate(q.to()), Boolean.TRUE.equals(q.includeCancelled()));
    if (q.teacherIds() != null) {
      Set<Integer> teachers = new HashSet<>(parseIntegerList(q.teacherIds()));
      rows = rows.stream()
          .filter(t -> t.getUser() != null && teachers.contains(t.getUser().getId()))
          .toList();
    }
    rows = hideOverridden(rows, org, date);
    return ApiResponseDto.success(rows.stream().map(this::toTimetableResponse).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<TimetableResponseDto>> byTeacher(
      List<Integer> teachers, com.ellifo.backend.dto.TimetableQueryDto q) {
    Integer org = currentUserService.organizationId(), year = q.academicYearId();
    List<Integer> standards = q.standardIds() == null ? List.of(-1) : parseIntegerList(q.standardIds());
    boolean noStandardFilter = standards.isEmpty() || standards.equals(List.of(-1));
    if (standards.isEmpty())
      standards = List.of(-1);
    LocalDate date = parseDate(q.date());
    List<Timetable> rows = repository.findForTeachers(
        org,
        year,
        teachers,
        noStandardFilter,
        standards,
        date,
        day(date),
        q.kind(), parseDate(q.from()), parseDate(q.to()), Boolean.TRUE.equals(q.includeCancelled()));
    rows = hideOverridden(rows, org, date);
    return ApiResponseDto.success(rows.stream().map(this::toTimetableResponse).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<TimetableResponseDto>> byStudent(Integer studentId, String dateText) {
    Integer org = currentUserService.organizationId(), year = currentUserService.academicYearId();
    LocalDate date = parseDate(dateText);
    if ("STUDENT".equalsIgnoreCase(currentUserService.role())) {
      var user = currentUserService.requireUser(currentUserService.userId());
      var own = studentRepository
          .findFirstByOrganization_IdAndEmailIgnoreCase(org, user.getEmail())
          .orElseThrow(
              () -> new ResponseStatusException(
                  HttpStatus.FORBIDDEN, "Student profile not found"));
      if (!own.getId().equals(studentId))
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Students can only view their own timetable");
    }
    if ("PARENT".equalsIgnoreCase(currentUserService.role())) {
      var user = currentUserService.requireUser(currentUserService.userId());
      boolean child = studentRepository
          .findAllByOrganization_IdAndParentEmailIgnoreCase(org, user.getEmail())
          .stream()
          .anyMatch(s -> s.getId().equals(studentId));
      if (!child)
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Parents can only view their children's timetables");
    }
    var standardId = studentStandardRepository
        .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(studentId, org, year)
        .map(s -> List.of(s.getStandard().getId()))
        .orElse(List.of());
    if (standardId.isEmpty())
      return ApiResponseDto.success(List.of());
    return ApiResponseDto.success(
        hideOverridden(
            repository.findForStandards(
                org, year, standardId, date, day(date), null, null, null, false),
            org,
            date)
            .stream()
            .map(this::toTimetableResponse)
            .toList());
  }

  public Integer currentTeacherId() {
    return currentUserService.userId();
  }

  @Transactional
  public ApiResponseDto<TimetableResponseDto> upsert(TimetableEntryRequestDto body) {
    Integer org = currentUserService.organizationId(), year = body.getAcademicYearId();
    Integer id = body.getId();
    Timetable t = findTimetableForUpsert(id, org);
    Integer standardId =
        body.getStandardId() == null && t.getStandard() != null
            ? t.getStandard().getId()
            : body.getStandardId();
    validateWriteScope(
        id == null ? "ADD" : "EDIT",
        standardId,
        body.getSubjectId() == null && t.getSubject() != null
            ? t.getSubject().getId()
            : body.getSubjectId(),
        t.getUser() == null ? null : t.getUser().getId());
    if (body.getStandardId() == null) body.setStandardId(standardId);
    applyTimetableEntry(t, body, org, year);
    applyTimetableOverride(t, body, org);
    if (!t.isCancelled()) {
      validateTeacherCanBeScheduled(t);
      validateWeekOff(t, org);
    }
    Instant now = Instant.now();
    if (t.getCreatedAt() == null) t.setCreatedAt(now);
    t.setUpdatedAt(now);
    if (!Boolean.TRUE.equals(body.getAllowConflict()) && !t.isCancelled()) {
      validateTimetableConflict(t, org, year, t.getId());
    }
    return ApiResponseDto.success(
        "Timetable entry saved successfully", toTimetableResponse(repository.save(t)));
  }

  /** Loads the existing scoped timetable entry or creates an empty entry for insertion. */
  private Timetable findTimetableForUpsert(Integer id, Integer organizationId) {
    if (id == null) return new Timetable();
    return repository.findScoped(id, organizationId)
        .orElseThrow(() -> notFound("Timetable entry not found"));
  }

  /** Applies the timetable fields and attaches organization-scoped entity references. */
  private void applyTimetableEntry(
      Timetable timetable, TimetableEntryRequestDto body, Integer organizationId, Integer yearId) {
    timetable.setOrganization(entityManager.getReference(Organization.class, organizationId));
    timetable.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    Integer standardId = body.getStandardId();
    timetable.setStandard(standardService.reference(standardId));
    Integer subjectId = body.getSubjectId();
    timetable.setSubject(subjectId == null ? null : subjectService.reference(subjectId));
    Integer teacherId = body.getUserId();
    timetable.setUser(teacherId == null ? null : userService.reference(teacherId));
    timetable.setSpecificDate(body.getSpecificDate());
    timetable.setDayOfWeek(
        timetable.getSpecificDate() == null ? body.getDayOfWeek() : day(timetable.getSpecificDate()));
    timetable.setStartTime(body.getStartTime());
    timetable.setEndTime(body.getEndTime());
    timetable.setPeriodName(body.getPeriodName());
    timetable.setType(body.getType());
    timetable.setRoomInfo(body.getRoomInfo());
    timetable.setActive(body.getActive() == null || body.getActive());
    timetable.setCancelled(Boolean.TRUE.equals(body.getCancelled()));
  }

  /** Connects an exception to its weekly source and resolves an existing date override. */
  private void applyTimetableOverride(
      Timetable timetable, TimetableEntryRequestDto body, Integer organizationId) {
    Integer overrideId = body.getOverrideOfId();
    if (overrideId == null) {
      timetable.setOverrideOf(null);
      timetable.setOverrideDate(null);
      timetable.setCancelled(false);
      return;
    }
    Timetable weekly = repository.findScoped(overrideId, organizationId)
        .orElseThrow(() -> notFound("Weekly period not found"));
    if (weekly.getSpecificDate() != null) throw badRequestException("Override source must be a weekly period");
    LocalDate overrideDate = body.getOverrideDate() == null
        ? timetable.getSpecificDate()
        : body.getOverrideDate();
    timetable.setOverrideOf(weekly);
    timetable.setOverrideDate(overrideDate);
    if (body.getId() == null) {
      repository.findOverride(organizationId, overrideId, overrideDate).ifPresent(existing -> {
        timetable.setId(existing.getId());
        timetable.setCreatedAt(existing.getCreatedAt());
      });
    }
    if (timetable.getSpecificDate() == null) timetable.setSpecificDate(overrideDate);
    timetable.setDayOfWeek(day(timetable.getSpecificDate()));
  }

  /** Prevents scheduling a teacher account that has already exited. */
  private void validateTeacherCanBeScheduled(Timetable timetable) {
    if (timetable.getUser() != null && !timetable.getUser().isActive()) {
      throw badRequestException("This teacher has exited and cannot be scheduled");
    }
  }

  private void validateWeekOff(Timetable timetable, Integer organizationId) {
    Set<String> weekOffDays = Set.of("SUNDAY");
    List<com.ellifo.backend.entity.OrganizationConfiguration> configurations =
        organizationConfigurationRepository.findAllByOrganization_IdAndConfigTypeAndActive(
            organizationId, "weekday_config", true);
    if (!configurations.isEmpty()) {
      Map<String, Object> configData = configurations.get(0).getConfigData();
      Object configuredDays = configData == null ? null : configData.get("week_off_days");
      if (configuredDays instanceof Collection<?> days) {
        weekOffDays = days.stream()
            .map(day -> Objects.toString(day, "").trim().toUpperCase(Locale.ROOT))
            .collect(java.util.stream.Collectors.toSet());
      }
    }
    TimetableDay day = timetable.getDayOfWeek();
    if (day != null && weekOffDays.contains(day.name())) {
      throw badRequestException(day + " is configured as a Week Off for this school.");
    }
  }

  /** Rejects overlapping class, teacher, or room periods unless conflict checks were bypassed. */
  private void validateTimetableConflict(
      Timetable timetable, Integer organizationId, Integer yearId, Integer timetableId) {
    // A break (including an assembly break) occupies time on the timetable,
    // but does not reserve a class, teacher, or room against other entries.
    if (timetable.getType() == TimetablePeriodType.BREAK) return;
    Set<Integer> replaced = new HashSet<>();
    if (timetable.getSpecificDate() != null) {
      repository.findScheduleCandidates(
              organizationId, yearId, timetable.getSpecificDate(), LocalDate.now(),
              timetable.getDayOfWeek(), -1)
          .stream()
          .filter(candidate -> candidate.getOverrideOf() != null
              && timetable.getSpecificDate().equals(candidate.getOverrideDate()))
          .forEach(candidate -> replaced.add(candidate.getOverrideOf().getId()));
    }
    boolean conflict = repository.findScheduleCandidates(
            organizationId, yearId, timetable.getSpecificDate(), LocalDate.now(),
            timetable.getDayOfWeek(), timetableId == null ? -1 : timetableId)
        .stream()
        .filter(candidate -> candidate.getType() != TimetablePeriodType.BREAK)
        .filter(candidate -> !replaced.contains(candidate.getId())
            && (timetable.getOverrideOf() == null
                || !timetable.getOverrideOf().getId().equals(candidate.getId())))
        .filter(candidate -> candidate.getStartTime().isBefore(timetable.getEndTime())
            && candidate.getEndTime().isAfter(timetable.getStartTime()))
        .anyMatch(candidate -> candidate.getStandard().getId().equals(timetable.getStandard().getId())
            || (timetable.getUser() != null && candidate.getUser() != null
                && candidate.getUser().getId().equals(timetable.getUser().getId()))
            || (timetable.getRoomInfo() != null && !timetable.getRoomInfo().isBlank()
                && timetable.getRoomInfo().equalsIgnoreCase(Objects.toString(candidate.getRoomInfo(), ""))));
    if (conflict) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Class, teacher, or room already has a period at this time");
    }
  }

  @Transactional
  public ApiResponseDto<List<TimetableResponseDto>> bulk(TimetableBulkRequestDto body) {
    List<TimetableEntryRequestDto> entries = body.getEntries();
    Integer org = currentUserService.organizationId();
    for (TimetableEntryRequestDto entry : entries) {
      Timetable existing =
          entry.getId() == null
              ? null
              : repository
                  .findScoped(entry.getId(), org)
                  .orElseThrow(() -> notFound("Timetable entry not found"));
      validateWriteScope(
          entry.getId() == null ? "ADD" : "EDIT",
          body.getStandardId(),
          entry.getSubjectId(),
          existing == null || existing.getUser() == null ? null : existing.getUser().getId());
    }
    entries.forEach(entry -> {
      entry.setStandardId(body.getStandardId());
      if (body.getAcademicYearId() != null) entry.setAcademicYearId(body.getAcademicYearId());
    });
    BatchSaveResult result = saveEntriesInBatch(
        entries, body.getAcademicYearId(), Boolean.TRUE.equals(body.getContinueOnError()));
    List<TimetableResponseDto> saved = result.saved();
    List<TimetableBulkFailureDto> failed = result.failures().stream()
        .map(failure -> new TimetableBulkFailureDto(
            failure.index(), failure.dayOfWeek(), failure.message()))
        .toList();
    return ApiResponseDto.success(
        failed.isEmpty()
            ? "Timetable updated successfully"
            : "Some timetable periods could not be saved",
        saved)
        .withExtra("count", saved.size())
        .withExtra("failed", failed);
  }

  @Transactional
  public ApiResponseDto<TimetableCopyWeekResponseDto> copyWeek(TimetableCopyWeekRequestDto body) {
    LocalDate from = body.getFromDate(), to = body.getToDate();
    long offset = ChronoUnit.DAYS.between(from, to);
    List<Integer> standards = body.getStandardIds() == null ? List.of() : body.getStandardIds();
    List<Integer> teachers = body.getTeacherIds() == null ? List.of() : body.getTeacherIds();
    for (Integer standardId : standards) {
      validateWriteScope("ADD", standardId, null, null);
    }
    List<Timetable> source = sourceWeekEntries(from, standards, teachers);
    for (Timetable entry : source) {
      validateWriteScope(
          "ADD",
          entry.getStandard().getId(),
          entry.getSubject() == null ? null : entry.getSubject().getId(),
          null);
    }
    WeekCopyResult copied = copyWeekEntries(source, offset);
    TimetableCopyWeekResponseDto result =
        new TimetableCopyWeekResponseDto(copied.created(), copied.skipped(), source.size());
    return ApiResponseDto.success(
        "Copied "
            + copied.created().size()
            + " of "
            + source.size()
            + " lectures"
            + (copied.skipped().isEmpty()
                ? ""
                : ", " + copied.skipped().size() + " skipped (clash)"),
        result);
  }

  private List<Timetable> sourceWeekEntries(
      LocalDate from, List<Integer> standardIds, List<Integer> teacherIds) {
    return repository
        .findAllByOrganization_IdAndAcademicYear_IdAndSpecificDateBetween(
            currentUserService.organizationId(),
            currentUserService.academicYearId(),
            from,
            from.plusDays(6))
        .stream()
        .filter(Timetable::isActive)
        .filter(entry -> entry.getSpecificDate() != null)
        .filter(entry -> standardIds.isEmpty() || standardIds.contains(entry.getStandard().getId()))
        .filter(
            entry ->
                teacherIds.isEmpty()
                    || entry.getUser() != null && teacherIds.contains(entry.getUser().getId()))
        .toList();
  }

  /** Copies dated lectures through the shared batch conflict validation and persistence flow. */
  private WeekCopyResult copyWeekEntries(List<Timetable> source, long dateOffset) {
    List<TimetableEntryRequestDto> requests = source.stream()
        .map(entry -> copiedWeekEntry(entry,
            entry.getSpecificDate().plusDays(dateOffset), dateOffset))
        .toList();
    BatchSaveResult result = saveEntriesInBatch(requests, currentUserService.academicYearId(), true);
    List<TimetableResponseDto> created = result.saved();
    List<TimetableCopyWeekResponseDto.SkippedPeriod> skipped = new ArrayList<>();
    for (BatchEntryFailure failure : result.failures()) {
      Timetable entry = source.get(failure.index());
      LocalDate targetDate = entry.getSpecificDate().plusDays(dateOffset);
      skipped.add(new TimetableCopyWeekResponseDto.SkippedPeriod(
          entry.getId(), targetDate, failure.message()));
    }
    return new WeekCopyResult(created, skipped);
  }

  /** Resolves batch references and schedule candidates once, then validates and saves the batch. */
  private BatchSaveResult saveEntriesInBatch(
      List<TimetableEntryRequestDto> requests, Integer requestedYearId, boolean continueOnError) {
    Integer organizationId = currentUserService.organizationId();
    Integer currentYearId = currentUserService.academicYearId();
    BatchContext context = loadBatchContext(requests, requestedYearId, currentYearId, organizationId);
    BatchPreparation preparation = prepareBatchRows(
        requests, requestedYearId, currentYearId, organizationId, context, continueOnError);
    List<TimetableResponseDto> saved = persistBatchRows(preparation.rows());
    return new BatchSaveResult(saved, preparation.failures());
  }

  /** Fetches all existing rows and related entities needed by the batch in a few scoped queries. */
  private BatchContext loadBatchContext(
      List<TimetableEntryRequestDto> requests,
      Integer requestedYearId,
      Integer currentYearId,
      Integer organizationId) {
    Set<Integer> yearIds = requests.stream()
        .map(request -> request.getAcademicYearId() == null ? requestedYearId : request.getAcademicYearId())
        .map(yearId -> yearId == null ? currentYearId : yearId)
        .filter(Objects::nonNull)
        .collect(java.util.stream.Collectors.toSet());
    List<Timetable> existingRows = yearIds.isEmpty()
        ? new ArrayList<>()
        : new ArrayList<>(repository.findAllForOrganizationYears(organizationId, yearIds));
    Set<Integer> requestedRowIds = requests.stream().map(TimetableEntryRequestDto::getId)
        .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    Set<Integer> weeklyIds = requests.stream().map(TimetableEntryRequestDto::getOverrideOfId)
        .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    requestedRowIds.addAll(weeklyIds);
    if (!requestedRowIds.isEmpty()) existingRows.addAll(
        repository.findAllScopedByIds(organizationId, requestedRowIds));
    if (!weeklyIds.isEmpty()) existingRows.addAll(
        repository.findAllOverridesForWeeklyEntries(organizationId, weeklyIds));
    existingRows = existingRows.stream().collect(java.util.stream.Collectors.toMap(
        Timetable::getId, row -> row, (first, ignored) -> first)).values().stream().toList();
    Map<Integer, Timetable> existingById = existingRows.stream()
        .collect(java.util.stream.Collectors.toMap(Timetable::getId, row -> row));
    BatchReferences references = loadBatchReferences(requests, organizationId, existingRows);
    return new BatchContext(existingById, references, new ArrayList<>(existingRows));
  }

  /** Validates each input against the preloaded schedule and accepted earlier batch entries. */
  private BatchPreparation prepareBatchRows(
      List<TimetableEntryRequestDto> requests,
      Integer requestedYearId,
      Integer currentYearId,
      Integer organizationId,
      BatchContext context,
      boolean continueOnError) {
    List<Timetable> scheduleCandidates = context.scheduleCandidates();
    List<Timetable> prepared = new ArrayList<>();
    List<BatchEntryFailure> failures = new ArrayList<>();
    Instant now = Instant.now();

    for (int index = 0; index < requests.size(); index++) {
      TimetableEntryRequestDto request = requests.get(index);
      try {
        Timetable timetable = prepareBatchEntry(
            request, organizationId,
            request.getAcademicYearId() == null
                ? (requestedYearId == null ? currentYearId : requestedYearId)
                : request.getAcademicYearId(),
            context.existingById(), context.references(), now);
        if (!Boolean.TRUE.equals(request.getAllowConflict()) && !timetable.isCancelled()
            && hasTimetableConflict(timetable, scheduleCandidates, LocalDate.now()))
          throw new ResponseStatusException(
              HttpStatus.CONFLICT, "Class, teacher, or room already has a period at this time");
        prepared.add(timetable);
        scheduleCandidates.add(timetable);
      } catch (RuntimeException exception) {
        if (!continueOnError) throw exception;
        failures.add(new BatchEntryFailure(
            index,
            request.getSpecificDate() == null
                ? request.getDayOfWeek()
                : day(request.getSpecificDate()),
            Objects.toString(exception.getMessage(), "Could not save entry")));
      }
    }
    return new BatchPreparation(prepared, failures);
  }

  /** Saves valid rows in one repository operation and maps them while their associations are loaded. */
  private List<TimetableResponseDto> persistBatchRows(List<Timetable> prepared) {
    if (prepared.isEmpty()) return List.of();
    return repository.saveAll(prepared).stream().map(this::toTimetableResponse).toList();
  }

  private record BatchContext(
      Map<Integer, Timetable> existingById,
      BatchReferences references,
      List<Timetable> scheduleCandidates) {}

  private record BatchPreparation(List<Timetable> rows, List<BatchEntryFailure> failures) {}

  private BatchReferences loadBatchReferences(
      List<TimetableEntryRequestDto> requests,
      Integer organizationId,
      List<Timetable> existingRows) {
    Set<Integer> standardIds = requests.stream().map(TimetableEntryRequestDto::getStandardId)
        .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    Set<Integer> subjectIds = requests.stream().map(TimetableEntryRequestDto::getSubjectId)
        .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    Set<Integer> teacherIds = requests.stream().map(TimetableEntryRequestDto::getUserId)
        .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    Map<Integer, com.ellifo.backend.entity.Standard> standards = standardIds.isEmpty()
        ? Map.of()
        : standardRepository.findAllByOrganization_IdAndIdIn(organizationId, standardIds).stream()
            .collect(java.util.stream.Collectors.toMap(com.ellifo.backend.entity.Standard::getId, item -> item));
    Map<Integer, com.ellifo.backend.entity.Subject> subjects = subjectIds.isEmpty()
        ? Map.of()
        : subjectRepository.findAllByOrganization_IdAndIdIn(organizationId, subjectIds).stream()
            .collect(java.util.stream.Collectors.toMap(com.ellifo.backend.entity.Subject::getId, item -> item));
    Map<Integer, com.ellifo.backend.entity.User> teachers = teacherIds.isEmpty()
        ? Map.of()
        : userRepository.findAllByOrganization_IdAndIdIn(organizationId, teacherIds).stream()
            .collect(java.util.stream.Collectors.toMap(com.ellifo.backend.entity.User::getId, item -> item));
    Map<Integer, Timetable> rowsById = existingRows.stream()
        .collect(java.util.stream.Collectors.toMap(Timetable::getId, row -> row));
    return new BatchReferences(standards, subjects, teachers, rowsById);
  }

  private Timetable prepareBatchEntry(
      TimetableEntryRequestDto request,
      Integer organizationId,
      Integer yearId,
      Map<Integer, Timetable> existingById,
      BatchReferences references,
      Instant now) {
    Timetable existing = request.getId() == null ? null : existingById.get(request.getId());
    if (request.getId() != null && existing == null) throw notFound("Timetable entry not found");
    Timetable timetable = new Timetable();
    if (existing != null) {
      timetable.setId(existing.getId());
      timetable.setCreatedAt(existing.getCreatedAt());
    }
    if (request.getUserId() != null) {
      com.ellifo.backend.entity.User teacher = references.teachers().get(request.getUserId());
      if (teacher == null) throw notFound("Teacher not found");
      if (!Boolean.TRUE.equals(request.getCancelled()) && !teacher.isActive())
        throw badRequestException("This teacher has exited and cannot be scheduled");
    }
    com.ellifo.backend.entity.Standard standard = references.standards().get(request.getStandardId());
    if (standard == null) throw notFound("Class not found");
    timetable.setOrganization(entityManager.getReference(Organization.class, organizationId));
    timetable.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    timetable.setStandard(standard);
    if (request.getSubjectId() != null && !references.subjects().containsKey(request.getSubjectId()))
      throw notFound("Subject not found");
    timetable.setSubject(request.getSubjectId() == null ? null : references.subjects().get(request.getSubjectId()));
    timetable.setUser(request.getUserId() == null ? null : references.teachers().get(request.getUserId()));
    timetable.setSpecificDate(request.getSpecificDate());
    timetable.setDayOfWeek(request.getSpecificDate() == null ? request.getDayOfWeek() : day(request.getSpecificDate()));
    timetable.setStartTime(request.getStartTime());
    timetable.setEndTime(request.getEndTime());
    timetable.setPeriodName(request.getPeriodName());
    timetable.setType(request.getType());
    timetable.setRoomInfo(request.getRoomInfo());
    timetable.setActive(request.getActive() == null || request.getActive());
    timetable.setCancelled(Boolean.TRUE.equals(request.getCancelled()));
    applyBatchOverride(timetable, request, references.rowsById());
    if (!timetable.isCancelled()) validateWeekOff(timetable, organizationId);
    if (timetable.getCreatedAt() == null) timetable.setCreatedAt(now);
    timetable.setUpdatedAt(now);
    return timetable;
  }

  private void applyBatchOverride(
      Timetable timetable,
      TimetableEntryRequestDto request,
      Map<Integer, Timetable> rowsById) {
    Integer overrideId = request.getOverrideOfId();
    if (overrideId == null) {
      timetable.setOverrideOf(null);
      timetable.setOverrideDate(null);
      timetable.setCancelled(false);
      return;
    }
    Timetable weekly = rowsById.get(overrideId);
    if (weekly == null) throw notFound("Weekly period not found");
    if (weekly.getSpecificDate() != null)
      throw badRequestException("Override source must be a weekly period");
    LocalDate overrideDate = request.getOverrideDate() == null
        ? timetable.getSpecificDate() : request.getOverrideDate();
    timetable.setOverrideOf(weekly);
    timetable.setOverrideDate(overrideDate);
    if (request.getId() == null) {
      rowsById.values().stream()
          .filter(row -> Objects.equals(row.getOverrideOf() == null ? null : row.getOverrideOf().getId(), overrideId)
              && Objects.equals(row.getOverrideDate(), overrideDate))
          .findFirst()
          .ifPresent(existing -> {
            timetable.setId(existing.getId());
            timetable.setCreatedAt(existing.getCreatedAt());
          });
    }
    if (timetable.getSpecificDate() == null) timetable.setSpecificDate(overrideDate);
    timetable.setDayOfWeek(day(timetable.getSpecificDate()));
  }

  private boolean hasTimetableConflict(
      Timetable timetable, List<Timetable> candidates, LocalDate today) {
    if (timetable.getType() == TimetablePeriodType.BREAK || timetable.isCancelled()) return false;
    Set<Integer> replaced = new HashSet<>();
    if (timetable.getSpecificDate() != null) {
      candidates.stream()
          .filter(candidate -> candidate.getOverrideOf() != null
              && timetable.getSpecificDate().equals(candidate.getOverrideDate()))
          .map(candidate -> candidate.getOverrideOf().getId())
          .forEach(replaced::add);
    }
    Integer ignoredId = timetable.getId();
    return candidates.stream()
        .filter(candidate -> Objects.equals(
            candidate.getAcademicYear().getId(), timetable.getAcademicYear().getId()))
        .filter(candidate -> candidate.isActive() && !candidate.isCancelled())
        .filter(candidate -> candidate.getType() != TimetablePeriodType.BREAK)
        .filter(candidate -> ignoredId == null || !ignoredId.equals(candidate.getId()))
        .filter(candidate -> !replaced.contains(candidate.getId()))
        .filter(candidate -> timetable.getOverrideOf() == null
            || !timetable.getOverrideOf().getId().equals(candidate.getId()))
        .filter(candidate -> matchesScheduleDate(timetable, candidate, today))
        .filter(candidate -> candidate.getStartTime().isBefore(timetable.getEndTime())
            && candidate.getEndTime().isAfter(timetable.getStartTime()))
        .anyMatch(candidate -> candidate.getStandard().getId().equals(timetable.getStandard().getId())
            || (timetable.getUser() != null && candidate.getUser() != null
                && candidate.getUser().getId().equals(timetable.getUser().getId()))
            || (timetable.getRoomInfo() != null && !timetable.getRoomInfo().isBlank()
                && timetable.getRoomInfo().equalsIgnoreCase(Objects.toString(candidate.getRoomInfo(), ""))));
  }

  private boolean matchesScheduleDate(Timetable timetable, Timetable candidate, LocalDate today) {
    if (timetable.getSpecificDate() != null)
      return timetable.getSpecificDate().equals(candidate.getSpecificDate())
          || (candidate.getSpecificDate() == null
              && timetable.getDayOfWeek().equals(candidate.getDayOfWeek()));
    return candidate.getSpecificDate() == null
            && timetable.getDayOfWeek().equals(candidate.getDayOfWeek())
        || candidate.getSpecificDate() != null
            && !candidate.getSpecificDate().isBefore(today)
            && timetable.getDayOfWeek().equals(candidate.getDayOfWeek());
  }

  private record BatchEntryFailure(int index, com.ellifo.backend.constants.TimetableDay dayOfWeek, String message) {}
  private record BatchSaveResult(List<TimetableResponseDto> saved, List<BatchEntryFailure> failures) {}
  private record BatchReferences(
      Map<Integer, com.ellifo.backend.entity.Standard> standards,
      Map<Integer, com.ellifo.backend.entity.Subject> subjects,
      Map<Integer, com.ellifo.backend.entity.User> teachers,
      Map<Integer, Timetable> rowsById) {}

  private TimetableEntryRequestDto copiedWeekEntry(
      Timetable entry, LocalDate targetDate, long dateOffset) {
    TimetableEntryRequestDto row = new TimetableEntryRequestDto();
    row.setAcademicYearId(currentUserService.academicYearId());
    row.setStandardId(entry.getStandard().getId());
    row.setSubjectId(entry.getSubject() == null ? null : entry.getSubject().getId());
    row.setUserId(entry.getUser() == null ? null : entry.getUser().getId());
    row.setSpecificDate(targetDate);
    row.setDayOfWeek(day(targetDate));
    row.setStartTime(entry.getStartTime());
    row.setEndTime(entry.getEndTime());
    row.setPeriodName(entry.getPeriodName());
    row.setType(entry.getType());
    row.setRoomInfo(entry.getRoomInfo());
    row.setActive(entry.isActive());
    row.setOverrideOfId(entry.getOverrideOf() == null ? null : entry.getOverrideOf().getId());
    row.setOverrideDate(
        entry.getOverrideDate() == null ? null : entry.getOverrideDate().plusDays(dateOffset));
    return row;
  }

  private record WeekCopyResult(
      List<TimetableResponseDto> created, List<TimetableCopyWeekResponseDto.SkippedPeriod> skipped) {}

  private void validateWriteScope(
      String action, Integer standardId, Integer subjectId, Integer createdById) {
    if ("ADMIN".equalsIgnoreCase(currentUserService.role())) return;

    Authentication authentication =
        SecurityContextHolder.getContext().getAuthentication();
    String scope = permissionEvaluator.classSubjectScope(authentication, action, "TIMETABLE");
    if (scope == null) throw new AccessDeniedException("Timetable write scope is not granted");
    if ("OWN".equals(scope)) {
      if (createdById != null && createdById.equals(currentUserService.userId())) return;
      throw new AccessDeniedException("Timetable entry is outside the caller's own scope");
    }
    if (standardId == null) {
      throw new AccessDeniedException("A class is required for scoped timetable writes");
    }
    boolean subjectScope = "SUBJECT".equals(scope);
    if (!"ALL".equals(scope)
        && !hasTeacherAssignment(standardId, subjectId, subjectScope)) {
      throw new AccessDeniedException("Class or subject is outside the caller's timetable scope");
    }

    String standardViewScope = permissionEvaluator.standardViewScope(authentication);
    if ("ALL".equals(standardViewScope)) return;
    boolean subjectViewScope = "SUBJECT".equals(standardViewScope);
    if (standardViewScope == null
        || !hasTeacherAssignment(standardId, null, subjectViewScope)) {
      throw new AccessDeniedException("Class is outside the caller's standard access scope");
    }
  }

  private boolean hasTeacherAssignment(
      Integer standardId, Integer subjectId, boolean subjectScope) {
    Integer yearId = currentUserService.academicYearId();
    return teacherAssignments.findForUser(
            currentUserService.userId(), currentUserService.organizationId())
        .stream()
        .filter(
            assignment ->
                yearId == null
                    || assignment.getAcademicYear() != null
                        && yearId.equals(assignment.getAcademicYear().getId()))
        .filter(
            assignment ->
                assignment.getStandard() != null
                    && standardId.equals(assignment.getStandard().getId()))
        .anyMatch(
            assignment ->
                !subjectScope
                    || "SUBJECT_TEACHER".equalsIgnoreCase(assignment.getType())
                        && (subjectId == null
                            || assignment.getSubject() != null
                                && subjectId.equals(assignment.getSubject().getId())));
  }

  @Transactional
  public ApiResponseDto<IdResponseDto> delete(Integer id) {
    Timetable t = repository.findScoped(id, currentUserService.organizationId())
        .orElseThrow(() -> notFound("Timetable entry not found"));
    validateWriteScope(
        "DELETE",
        t.getStandard() == null ? null : t.getStandard().getId(),
        t.getSubject() == null ? null : t.getSubject().getId(),
        t.getUser() == null ? null : t.getUser().getId());
    repository.delete(t);
    return ApiResponseDto.success(
        "Timetable entry deleted successfully", new IdResponseDto(id));
  }

  private TimetableResponseDto toTimetableResponse(Timetable timetable) {
    var standard = timetable.getStandard();
    var subject = timetable.getSubject();
    var user = timetable.getUser();
    return new TimetableResponseDto(
        timetable.getId(),
        timetable.getOrganization().getId(),
        timetable.getAcademicYear().getId(),
        standard.getId(),
        subject == null ? null : subject.getId(),
        user == null ? null : user.getId(),
        timetable.getSpecificDate(),
        timetable.getDayOfWeek(),
        timetable.getStartTime(),
        timetable.getEndTime(),
        timetable.getPeriodName(),
        timetable.getType(),
        timetable.getRoomInfo(),
        timetable.isActive(),
        timetable.getOverrideOf() == null ? null : timetable.getOverrideOf().getId(),
        timetable.getOverrideDate(),
        timetable.isCancelled(),
        new TimetableResponseDto.StandardSummary(
            standard.getId(), standard.getClassName(), standard.getSection()),
        subject == null
            ? null
            : new TimetableResponseDto.SubjectSummary(subject.getId(), subject.getName()),
        user == null
            ? null
            : new TimetableResponseDto.UserSummary(
                user.getId(), user.getFirstName(), user.getLastName()));
  }

  private List<Timetable> hideOverridden(List<Timetable> rows, Integer org, LocalDate date) {
    if (date == null)
      return rows;
    Set<Integer> replaced = new HashSet<>(repository.findReplacedWeeklyIds(org, date));
    if (replaced.isEmpty())
      return rows;
    return rows.stream()
        .filter(t -> t.getSpecificDate() != null || !replaced.contains(t.getId()))
        .toList();
  }

  private TimetableDay day(LocalDate date) {
    return date == null
        ? null
        : TimetableDay.valueOf(date.getDayOfWeek().name());
  }

  private LocalDate parseDate(Object value) {
    if (value == null || String.valueOf(value).isBlank())
      return null;
    try {
      return LocalDate.parse(String.valueOf(value));
    } catch (Exception e) {
      throw badRequestException("Dates must use yyyy-MM-dd format");
    }
  }

  private LocalTime time(String value) {
    try {
      return LocalTime.parse(value.length() == 5 ? value + ":00" : value);
    } catch (Exception e) {
      throw badRequestException("Times must use HH:mm or HH:mm:ss format");
    }
  }

  private List<Integer> parseIntegerList(Object value) {
    if (value == null)
      return List.of();
    List<String> parts = new ArrayList<>();
    if (value instanceof Collection<?> c)
      c.forEach(v -> parts.add(String.valueOf(v)));
    else
      parts.addAll(Arrays.asList(String.valueOf(value).split(",")));
    List<Integer> out = new ArrayList<>();
    for (String part : parts)
      try {
        int id = Integer.parseInt(part.trim());
        if (id > 0)
          out.add(id);
      } catch (Exception ignored) {
      }
    return out;
  }

}
