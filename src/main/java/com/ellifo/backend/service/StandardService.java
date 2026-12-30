package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StandardRequestDto;
import com.ellifo.backend.dto.StandardResponseDto;
import com.ellifo.backend.dto.StandardDeleteResponseDto;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.StudentSubjectRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.SubjectAttendanceRepository;
import com.ellifo.backend.repository.TimetableRepository;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.PermissionEvaluator;
import java.time.Instant;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.EntityManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Service
@RequiredArgsConstructor
public class StandardService {
  private final StandardRepository standardRepository;
  private final EntityManager entityManager;
  private final CurrentUserService currentUserService;
  private final PermissionEvaluator permissionEvaluator;
  private final TeacherStandardSubjectRepository assignmentRepository;
  private final SubjectRepository subjectRepository;
  private final StudentSubjectRepository studentSubjectRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final AttendanceRepository attendanceRepository;
  private final SubjectAttendanceRepository subjectAttendanceRepository;
  private final TimetableRepository timetableRepository;

  @RequiresPermission(value = "VIEW_STANDARD", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<List<StandardResponseDto>> listForUser(Integer userId) {
    User user = currentUserService.requireUser(userId);
    Integer yearId = currentUserService.academicYearId();
    Integer organizationId = user.getOrganization().getId();

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    String role = Objects.toString(currentUserService.role(), "");
    String scope = permissionEvaluator.standardViewScope(authentication);

    boolean fullAccess = "ADMIN".equalsIgnoreCase(role)
        || "ALL".equals(scope)
        || permissionEvaluator.allows(authentication, "VIEW_STANDARD", false);

    if (fullAccess) {
      List<StandardResponseDto> allStandards = list(organizationId, yearId).data();
      if ((allStandards == null || allStandards.isEmpty()) && yearId != null) {
        allStandards = list(organizationId, null).data();
      }
      return ApiResponseDto.success(allStandards == null ? List.of() : allStandards);
    }

    if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role)) {
      return list(organizationId, yearId,
          Set.copyOf(currentUserService.accessibleStandardIds()));
    }

    if (scope == null) return ApiResponseDto.success(List.of());

    boolean subjectScope = "SUBJECT".equals(scope);
    Set<Integer> allowedStandardIds = assignmentRepository
        .findForUser(currentUserService.userId(), organizationId).stream()
        .filter(assignment -> yearId == null || assignment.getAcademicYear() == null
            || yearId.equals(assignment.getAcademicYear().getId()))
        .filter(assignment -> !subjectScope
            || "SUBJECT_TEACHER".equalsIgnoreCase(assignment.getType()))
        .map(assignment -> assignment.getStandard() == null
            ? null : assignment.getStandard().getId())
        .filter(Objects::nonNull)
        .collect(java.util.stream.Collectors.toSet());
    return list(organizationId, yearId, allowedStandardIds);
  }

  @RequiresPermission("ADD_STANDARD")
  @Transactional
  public ApiResponseDto<StandardResponseDto> createForUser(
      Integer userId, StandardRequestDto input) {
    User user = currentUserService.requireUser(userId);
    Integer yearId = currentUserService.academicYearId();
    return create(user.getOrganization().getId(), yearId, input);
  }

  public Standard requireInOrganization(Integer standardId, Integer organizationId) {
    return standardRepository
        .findByIdAndOrganization_Id(standardId, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
  }

  /** Returns a lazy JPA reference without selecting the standard row. */
  public Standard reference(Integer standardId) {
    return standardRepository.getReferenceById(standardId);
  }

  @RequiresPermission("EDIT_STANDARD")
  @Transactional
  public ApiResponseDto<StandardResponseDto> updateForUser(
      Integer userId, Integer standardId, StandardRequestDto input) {
    return update(currentUserService.organizationId(), standardId, input);
  }

  @RequiresPermission("DELETE_STANDARD")
  @Transactional
  public ApiResponseDto<StandardDeleteResponseDto> deleteForUser(Integer userId, Integer standardId) {
    return delete(currentUserService.organizationId(), standardId);
  }

  @Transactional
  public ApiResponseDto<?> applySetup(List<?> requestedClasses) {
    if (requestedClasses == null || requestedClasses.isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one class to create");
    Integer organizationId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
    AcademicYear year = entityManager.getReference(AcademicYear.class, yearId);
    Organization organization = entityManager.getReference(Organization.class, organizationId);
    int standardsCreated = 0, standardsSkipped = 0, subjectsCreated = 0, subjectsSkipped = 0;
    List<Map<String, Object>> createdStandards = new ArrayList<>();

    for (Object rawClass : requestedClasses) {
      if (!(rawClass instanceof Map<?, ?> entry)) continue;
      String className = text(entry.get("class_name"));
      if (className == null) continue;
      String section = text(entry.get("section"));
      String stream = text(entry.get("stream"));
      String room = text(entry.get("room_name"));
      List<Standard> existingStandards = standardRepository
          .findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId);
      Standard standard = existingStandards.stream()
          .filter(s -> className.equals(s.getClassName())
              && Objects.equals(section, s.getSection())
              && Objects.equals(stream, s.getStream()))
          .findFirst().orElse(null);
      if (standard == null) {
        standard = new Standard();
        standard.setOrganization(organization);
        standard.setAcademicYear(year);
        standard.setClassName(className);
        standard.setSection(section);
        standard.setStream(stream);
        standard.setRoomName(room);
        standard.setCreatedAt(Instant.now());
        standard.setUpdatedAt(Instant.now());
        standard = standardRepository.saveAndFlush(standard);
        standardsCreated++;
        Map<String, Object> created = new LinkedHashMap<>();
        created.put("id", standard.getId());
        created.put("class_name", className);
        created.put("section", section);
        created.put("stream", stream);
        createdStandards.add(created);
      } else {
        standardsSkipped++;
      }

      Object rawSubjects = entry.get("subjects");
      if (!(rawSubjects instanceof List<?> requestedSubjects)) continue;
      Integer standardId = standard.getId();
      List<Subject> existingSubjects = subjectRepository
          .findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId);
      for (Object rawSubject : requestedSubjects) {
        if (!(rawSubject instanceof Map<?, ?> subjectData)) continue;
        String name = text(subjectData.get("name"));
        if (name == null) continue;
        String code = text(subjectData.get("code"));
        boolean duplicate = existingSubjects.stream()
            .filter(s -> s.getStandard() != null
                && Objects.equals(s.getStandard().getId(), standardId))
            .anyMatch(s -> code != null
                ? code.equalsIgnoreCase(Objects.toString(s.getCode(), "").trim())
                : name.equalsIgnoreCase(Objects.toString(s.getName(), "").trim()));
        if (duplicate) {
          subjectsSkipped++;
          continue;
        }
        boolean codeUsedElsewhere = code != null && existingSubjects.stream()
            .anyMatch(s -> (s.getStandard() == null
                || !Objects.equals(s.getStandard().getId(), standardId))
                && code.equalsIgnoreCase(Objects.toString(s.getCode(), "").trim()));
        Subject subject = new Subject();
        subject.setOrganization(organization);
        subject.setStandard(standard);
        subject.setAcademicYear(year);
        subject.setName(name);
        subject.setCode(codeUsedElsewhere ? null : code);
        subject.setDescription(text(subjectData.get("description")));
        subject.setActive(true);
        subject.setElective(Boolean.TRUE.equals(subjectData.get("is_elective")));
        subject.setCreatedAt(Instant.now());
        subject.setUpdatedAt(Instant.now());
        subjectRepository.save(subject);
        existingSubjects.add(subject);
        subjectsCreated++;
      }
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("standards_created", standardsCreated);
    result.put("standards_skipped", standardsSkipped);
    result.put("subjects_created", subjectsCreated);
    result.put("subjects_skipped", subjectsSkipped);
    result.put("created_standards", createdStandards);
    String message = "Created " + standardsCreated + " classes and " + subjectsCreated + " subjects";
    return ApiResponseDto.success(message, result);
  }

  private String text(Object value) {
    String result = value == null ? null : value.toString().trim();
    return result == null || result.isEmpty() ? null : result;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StandardResponseDto>> list(
      Integer organizationId, Integer academicYearId) {
    return list(organizationId, academicYearId, null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StandardResponseDto>> list(
      Integer organizationId, Integer academicYearId, Set<Integer> allowedStandardIds) {
    List<StandardResponseDto> data = (academicYearId == null
        ? standardRepository.findAllByOrganization_Id(organizationId)
        : standardRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId))
            .stream()
            .filter(
                standard ->
                    allowedStandardIds == null || allowedStandardIds.contains(standard.getId()))
            .map(this::toResponse)
            .toList();
    return ApiResponseDto.success(data);
  }

  @Transactional
  public ApiResponseDto<StandardResponseDto> create(
      Integer organizationId, Integer yearId, StandardRequestDto input) {
    String className = input.getClass_name();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
    String section = input.getSection();
    String stream = input.getStream();
    if (standardRepository.existsByOrganization_IdAndAcademicYear_IdAndClassNameAndSectionAndStream(
        organizationId, yearId, className, section, stream)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Standard already exists");
    }
    Standard standard = new Standard();
    standard.setOrganization(entityManager.getReference(Organization.class, organizationId));
    standard.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    standard.setClassName(className);
    standard.setSection(section);
    standard.setStream(stream);
    standard.setRoomName(input.getRoom_name());
    standard.setCreatedAt(Instant.now());
    standard.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Standard created", toResponse(standardRepository.save(standard)));
  }

  @Transactional
  public ApiResponseDto<StandardResponseDto> update(
      Integer orgId, Integer id, StandardRequestDto input) {
    Standard standard =
        standardRepository
            .findByIdAndOrganization_Id(id, orgId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
    if (input.getClass_name() != null) standard.setClassName(input.getClass_name());
    if (input.getSection() != null) standard.setSection(input.getSection());
    if (input.getStream() != null) standard.setStream(input.getStream());
    if (input.getRoom_name() != null) standard.setRoomName(input.getRoom_name());
    standard.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Standard updated", toResponse(standard));
  }

  @Transactional
  public ApiResponseDto<StandardDeleteResponseDto> delete(Integer orgId, Integer id) {
    Standard standard =
        standardRepository
            .findByIdAndOrganization_Id(id, orgId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
    if (timetableRepository.existsByOrganization_IdAndStandard_Id(orgId, id)
        || attendanceRepository.existsByOrganization_IdAndStandard_Id(orgId, id)
        || subjectAttendanceRepository.existsByOrganization_IdAndStandard_Id(orgId, id)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Class cannot be deleted while timetable or attendance records are linked to it");
    }
    List<Integer> subjectIds =
        subjectRepository.findAllByOrganization_IdAndStandard_Id(orgId, id).stream()
            .map(com.ellifo.backend.entity.Subject::getId)
            .toList();
    if (!subjectIds.isEmpty()) {
      studentSubjectRepository.deleteAllByOrganization_IdAndSubject_IdIn(orgId, subjectIds);
      assignmentRepository.deleteAllByOrganization_IdAndSubject_IdIn(orgId, subjectIds);
      subjectRepository.deleteAllByIdInBatch(subjectIds);
    }
    assignmentRepository.deleteAllByOrganization_IdAndStandard_Id(orgId, id);
    studentStandardRepository.deleteAllByOrganization_IdAndStandard_Id(orgId, id);
    standardRepository.delete(standard);
    return ApiResponseDto.success(
        "Standard and its subject mappings deleted", new StandardDeleteResponseDto(subjectIds.size()));
  }

  private StandardResponseDto toResponse(Standard standard) {
    return new StandardResponseDto(
        standard.getId(),
        standard.getClassName(),
        standard.getSection(),
        standard.getStream(),
        standard.getRoomName(),
        standard.getOrganization().getId(),
        standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId(),
        standard.getCreatedAt(),
        standard.getUpdatedAt());
  }

}
