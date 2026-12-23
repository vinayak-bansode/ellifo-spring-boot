package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SubjectRequestDto;
import com.ellifo.backend.dto.SubjectCopyRequestDto;
import com.ellifo.backend.dto.ElectiveStudentsRequestDto;
import com.ellifo.backend.dto.SubjectResponseDto;
import com.ellifo.backend.dto.SubjectListItemResponseDto;
import com.ellifo.backend.dto.SubjectCopyResponseDto;
import com.ellifo.backend.dto.ElectiveStudentResponseDto;
import com.ellifo.backend.dto.ElectiveStudentsResponseDto;
import com.ellifo.backend.dto.ElectiveStudentsAssignedResponseDto;
import com.ellifo.backend.dto.EmptyDataResponseDto;
import com.ellifo.backend.entity.StudentSubject;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.StudentSubjectRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.RequiresPermission;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.EntityManager;

@Service
@RequiredArgsConstructor
public class SubjectService {
  private final SubjectRepository subjectRepository;
  private final StudentSubjectRepository studentSubjectRepository;
  private final TeacherStandardSubjectRepository teacherStandardSubjectRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final CurrentUserService currentUserService;
  private final StandardService standardService;
  private final EntityManager entityManager;

  public Subject requireInOrganization(Integer subjectId, Integer organizationId) {
    return subjectRepository
        .findByIdAndOrganization_Id(subjectId, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found"));
  }

  /** Returns a lazy JPA reference without selecting the subject row. */
  public Subject reference(Integer subjectId) {
    return subjectRepository.getReferenceById(subjectId);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<SubjectListItemResponseDto>> listByOrganization(Integer organizationId) {
    Integer academicYearId = currentUserService.academicYearId();
    if (academicYearId == null) return ApiResponseDto.success(java.util.List.of());
    var data =
        subjectRepository
            .findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId)
            .stream()
            .map(
                subject -> {
                  return toSubjectListItem(subject, organizationId);
                })
            .toList();
    return ApiResponseDto.success(data);
  }

  @RequiresPermission("ADD_SUBJECT")
  @Transactional
  public ApiResponseDto<SubjectResponseDto> create(SubjectRequestDto input) {
    Integer organizationId = currentUserService.organizationId();

    Integer standardId = input.getStandardId();
    var standard =
        standardId == null
            ? null
            : standardService.reference(standardId);
    Integer yearId = input.getAcademicYearId();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");

    Subject subject = new Subject();
    subject.setOrganization(entityManager.getReference(Organization.class, organizationId));
    subject.setStandard(standard);
    subject.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    subject.setName(input.getName());
    subject.setCode(input.getCode());
    subject.setDescription(input.getDescription());
    subject.setActive(input.getActive() == null || input.getActive());
    subject.setElective(Boolean.TRUE.equals(input.getElective()));
    subject.setCreatedAt(Instant.now());
    subject.setUpdatedAt(Instant.now());
    subject = subjectRepository.save(subject);
    return ApiResponseDto.success("Subject created", toResponse(subject));
  }

  @RequiresPermission("ADD_SUBJECT")
  @Transactional
  public ApiResponseDto<SubjectCopyResponseDto> copyToStandard(SubjectCopyRequestDto input) {
    Integer organizationId = currentUserService.organizationId();
    Integer fromStandardId = input.getFromStandardId();
    Integer toStandardId = input.getToStandardId();
    SubjectCopyScope copyScope = requireCurrentAcademicYearForCopy(fromStandardId, toStandardId);
    Integer academicYearId = copyScope.academicYearId();
    var targetStandard = copyScope.targetStandard();
    var sourceSubjects =
        subjectRepository.findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
            organizationId, fromStandardId, academicYearId);
    Set<String> existingNames =
        new HashSet<>(
            subjectRepository
                .findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
                    organizationId, toStandardId, academicYearId)
                .stream()
                .map(subject -> subject.getName().trim().toLowerCase())
                .toList());
    List<Subject> additions = copiedSubjects(sourceSubjects, existingNames, targetStandard);
    int skippedCount = sourceSubjects.size() - additions.size();
    if (!additions.isEmpty()) subjectRepository.saveAll(additions);
    return ApiResponseDto.success(
        "Subjects copied",
        new SubjectCopyResponseDto(additions.size(), skippedCount));
  }

  /** Ensures subject copying stays within two different classes of the current academic year. */
  private SubjectCopyScope requireCurrentAcademicYearForCopy(
      Integer fromStandardId, Integer toStandardId) {
    if (fromStandardId.equals(toStandardId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Source and target classes must be different");
    }
    Integer academicYearId = currentUserService.academicYearId();
    if (academicYearId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
    }
    Integer organizationId = currentUserService.organizationId();
    var sourceStandard = standardService.requireInOrganization(fromStandardId, organizationId);
    var targetStandard = standardService.requireInOrganization(toStandardId, organizationId);
    if (sourceStandard.getAcademicYear() == null
        || targetStandard.getAcademicYear() == null
        || !academicYearId.equals(sourceStandard.getAcademicYear().getId())
        || !academicYearId.equals(targetStandard.getAcademicYear().getId())) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Class not found in the current academic year");
    }
    return new SubjectCopyScope(academicYearId, targetStandard);
  }

  /** Copies source subjects whose names do not already exist in the target class. */
  private List<Subject> copiedSubjects(
      List<Subject> sourceSubjects, Set<String> existingNames, Standard targetStandard) {
    List<Subject> additions = new ArrayList<>();
    for (Subject source : sourceSubjects) {
      String normalizedName = source.getName().trim().toLowerCase();
      if (!existingNames.add(normalizedName)) {
        continue;
      }
      Subject copy = new Subject();
      copy.setOrganization(source.getOrganization());
      copy.setStandard(targetStandard);
      copy.setAcademicYear(source.getAcademicYear());
      copy.setName(source.getName());
      copy.setCode(source.getCode());
      copy.setDescription(source.getDescription());
      copy.setActive(source.isActive());
      copy.setElective(source.isElective());
      copy.setCreatedAt(Instant.now());
      copy.setUpdatedAt(Instant.now());
      additions.add(copy);
    }
    return additions;
  }

  private record SubjectCopyScope(Integer academicYearId, Standard targetStandard) {}

  @RequiresPermission("EDIT_SUBJECT")
  @Transactional
  public ApiResponseDto<SubjectResponseDto> update(Integer subjectId, SubjectRequestDto input) {
    Integer organizationId = currentUserService.organizationId();
    Subject subject = requireInOrganization(subjectId, organizationId);
    Integer standardId = input.getStandardId();
    var standard =
        standardId == null
            ? null
            : standardService.reference(standardId);
    subject.setStandard(standard);
    subject.setName(input.getName());
    subject.setCode(input.getCode());
    subject.setDescription(input.getDescription());
    if (input.getActive() != null) subject.setActive(input.getActive());
    if (input.getElective() != null) subject.setElective(input.getElective());
    Integer yearId = input.getAcademicYearId();
    if (yearId != null)
      subject.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    subject.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Subject updated", toResponse(subject));
  }

  @RequiresPermission("DELETE_SUBJECT")
  @Transactional
  public ApiResponseDto<EmptyDataResponseDto> delete(Integer subjectId) {
    Integer organizationId = currentUserService.organizationId();
    Subject subject = requireInOrganization(subjectId, organizationId);
    studentSubjectRepository.deleteAllByOrganization_IdAndSubject_IdIn(
        organizationId, java.util.List.of(subjectId));
    teacherStandardSubjectRepository.deleteAllByOrganization_IdAndSubject_IdIn(
        organizationId, java.util.List.of(subjectId));
    subjectRepository.delete(subject);
    return ApiResponseDto.success("Subject deleted", new EmptyDataResponseDto());
  }

  @RequiresPermission("EDIT_SUBJECT")
  @Transactional(readOnly = true)
  public ApiResponseDto<ElectiveStudentsResponseDto> electiveStudents(Integer subjectId) {
    Integer organizationId = currentUserService.organizationId();
    Integer academicYearId = currentUserService.academicYearId();
    Subject subject = requireElectiveSubject(subjectId, organizationId, academicYearId);
    Integer standardId = subject.getStandard().getId();
    var classMappings =
        studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            standardId, organizationId, academicYearId);
    Set<Integer> enrolledIds =
        studentSubjectRepository
            .findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
                organizationId, subjectId, academicYearId)
            .stream()
            .map(mapping -> mapping.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    List<ElectiveStudentResponseDto> students =
        classMappings.stream()
            .map(mapping -> mapping.getStudent())
            .filter(student -> Boolean.TRUE.equals(student.getActive()))
            .map(
                student -> {
                  return new ElectiveStudentResponseDto(
                      student.getId(), student.getFirstName(), student.getLastName(),
                      student.getRollNumber(), enrolledIds.contains(student.getId()));
                })
            .toList();
    return ApiResponseDto.success("Students loaded", new ElectiveStudentsResponseDto(students));
  }

  @RequiresPermission("EDIT_SUBJECT")
  @Transactional
  public ApiResponseDto<ElectiveStudentsAssignedResponseDto> assignElectiveStudents(
      Integer subjectId, ElectiveStudentsRequestDto input) {
    Integer organizationId = currentUserService.organizationId();
    Integer academicYearId = currentUserService.academicYearId();
    Subject subject = requireElectiveSubject(subjectId, organizationId, academicYearId);
    Set<Integer> selectedIds = new HashSet<>(input.getStudentIds());
    Map<Integer, com.ellifo.backend.entity.Student> classStudents =
        activeStudentsInElectiveClass(subject, organizationId, academicYearId, selectedIds);
    List<StudentSubject> existing =
        studentSubjectRepository.findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
            organizationId, subjectId, academicYearId);
    removeUnselectedElectiveStudents(existing, selectedIds);
    addSelectedElectiveStudents(subject, classStudents, existing, selectedIds);
    return ApiResponseDto.success(
        "Elective students updated", new ElectiveStudentsAssignedResponseDto(selectedIds.size()));
  }

  /** Resolves the active class roster once and rejects selected students outside this class. */
  private Map<Integer, com.ellifo.backend.entity.Student> activeStudentsInElectiveClass(
      Subject subject, Integer organizationId, Integer academicYearId, Set<Integer> selectedIds) {
    Map<Integer, com.ellifo.backend.entity.Student> classStudents = new HashMap<>();
    studentStandardRepository
        .findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
            subject.getStandard().getId(), organizationId, academicYearId)
        .stream()
        .map(mapping -> mapping.getStudent())
        .filter(student -> Boolean.TRUE.equals(student.getActive()))
        .forEach(student -> classStudents.put(student.getId(), student));
    if (!classStudents.keySet().containsAll(selectedIds))
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Every selected student must belong to this class in the current academic year");
    return classStudents;
  }

  private void removeUnselectedElectiveStudents(
      List<StudentSubject> existing, Set<Integer> selectedIds) {
    List<StudentSubject> removed =
        existing.stream()
            .filter(mapping -> !selectedIds.contains(mapping.getStudent().getId()))
            .toList();
    if (!removed.isEmpty()) studentSubjectRepository.deleteAll(removed);
  }

  private void addSelectedElectiveStudents(
      Subject subject,
      Map<Integer, com.ellifo.backend.entity.Student> classStudents,
      List<StudentSubject> existing,
      Set<Integer> selectedIds) {
    Set<Integer> alreadyEnrolled =
        existing.stream()
            .filter(mapping -> selectedIds.contains(mapping.getStudent().getId()))
            .map(mapping -> mapping.getStudent().getId())
            .collect(java.util.stream.Collectors.toSet());
    List<StudentSubject> additions = new ArrayList<>();
    for (Integer studentId : selectedIds) {
      if (alreadyEnrolled.contains(studentId)) continue;
      StudentSubject mapping = new StudentSubject();
      mapping.setOrganization(subject.getOrganization());
      mapping.setAcademicYear(subject.getAcademicYear());
      mapping.setSubject(subject);
      mapping.setStudent(classStudents.get(studentId));
      mapping.setCreatedAt(Instant.now());
      mapping.setUpdatedAt(Instant.now());
      additions.add(mapping);
    }
    if (!additions.isEmpty()) studentSubjectRepository.saveAll(additions);
  }

  private Subject requireElectiveSubject(
      Integer subjectId, Integer organizationId, Integer academicYearId) {
    if (academicYearId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
    }
    Subject subject = requireInOrganization(subjectId, organizationId);
    if (!subject.isElective()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Students can only be assigned to elective subjects");
    }
    if (subject.getStandard() == null || subject.getAcademicYear() == null) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "Elective subject class was not found in the current academic year");
    }
    var standard =
        standardService.requireInOrganization(subject.getStandard().getId(), organizationId);
    if (standard.getAcademicYear() == null
        || !academicYearId.equals(subject.getAcademicYear().getId())
        || !academicYearId.equals(standard.getAcademicYear().getId())) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "Elective subject class was not found in the current academic year");
    }
    return subject;
  }

  private SubjectResponseDto toResponse(Subject subject) {
    return new SubjectResponseDto(
        subject.getId(),
        subject.getOrganization().getId(),
        subject.getStandard() == null ? null : subject.getStandard().getId(),
        subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId(),
        subject.getName(),
        subject.getCode(),
        subject.getDescription(),
        subject.isActive(),
        subject.isElective(),
        subject.getCreatedAt(),
        subject.getUpdatedAt());
  }

  private SubjectListItemResponseDto toSubjectListItem(Subject subject, Integer organizationId) {
    return new SubjectListItemResponseDto(
        subject.getId(),
        organizationId,
        subject.getStandard() == null ? null : subject.getStandard().getId(),
        subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId(),
        subject.getName(),
        subject.getCode(),
        subject.getDescription(),
        subject.isActive(),
        subject.isElective());
  }

}
