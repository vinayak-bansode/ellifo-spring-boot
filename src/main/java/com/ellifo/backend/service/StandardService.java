package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StandardRequestDto;
import com.ellifo.backend.dto.StandardResponseDto;
import com.ellifo.backend.dto.StandardDeleteResponseDto;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.StudentSubjectRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.RequiresPermission;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.EntityManager;

@Service
@RequiredArgsConstructor
public class StandardService {
  private final StandardRepository standardRepository;
  private final EntityManager entityManager;
  private final CurrentUserService currentUserService;
  private final TeacherStandardSubjectRepository assignmentRepository;
  private final SubjectRepository subjectRepository;
  private final StudentSubjectRepository studentSubjectRepository;
  private final StudentStandardRepository studentStandardRepository;

  @RequiresPermission(value = "VIEW_STANDARD", allowScoped = true)
  @Transactional(readOnly = true)
  public ApiResponseDto<List<StandardResponseDto>> listForUser(Integer userId) {
    User user = currentUserService.requireUser(userId);
    Integer yearId = currentUserService.academicYearId();
    return list(user.getOrganization().getId(), yearId);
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

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StandardResponseDto>> list(
      Integer organizationId, Integer academicYearId) {
    return list(organizationId, academicYearId, null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StandardResponseDto>> list(
      Integer organizationId, Integer academicYearId, Set<Integer> allowedStandardIds) {
    List<StandardResponseDto> data =
        standardRepository
            .findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId)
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
