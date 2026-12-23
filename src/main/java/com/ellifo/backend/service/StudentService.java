package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StudentRequestDto;
import com.ellifo.backend.dto.StudentStandardQueryDto;
import com.ellifo.backend.dto.StudentResponseDto;
import com.ellifo.backend.dto.BulkStudentMoveResponseDto;
import com.ellifo.backend.dto.StandardSummaryDto;
import com.ellifo.backend.dto.StudentMoveFailureDto;
import com.ellifo.backend.dto.StudentMoveResponseDto;
import com.ellifo.backend.dto.StudentOrganizationListItemDto;
import com.ellifo.backend.dto.StudentPhotoResponseDto;
import com.ellifo.backend.dto.CountResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.dto.StudentStandardListItemDto;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class StudentService {
  private final StudentRepository studentRepository;
  private final StudentImportExportService importExportService;
  private final StudentStandardRepository studentStandardRepository;
  private final StandardRepository standardRepository;
  private final OrganizationService organizationService;
  private final AcademicYearService academicYearService;
  private final OrganizationAssetStorageService assetStorageService;
  private final CurrentUserService currentUserService;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StudentOrganizationListItemDto>> listByOrganization(Integer organizationId) {
    var data =
        studentRepository.findAllByOrganization_Id(organizationId).stream()
            .map(
                student -> {
                  return new StudentOrganizationListItemDto(
                      student.getId(), student.getFirstName(), student.getMiddleName(),
                      student.getLastName(), student.getEmail(), student.getPhone(),
                      student.getDateOfBirth(), student.getGender(), student.getClassName(),
                      student.getSection(), student.getStream(), student.getAdmissionDate(),
                      organizationId, student.getStatus(), student.getActive());
                })
            .toList();
    return ApiResponseDto.success("Students retrieved successfully", data)
        .withExtra("count", data.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StudentStandardListItemDto>> listByStandard(
      Integer organizationId, StudentStandardQueryDto request) {
    Integer standardId = request.getStandardId();
    Integer academicYearId = request.getAcademicYearId();
    List<StudentStandardListItemDto> data =
        importExportService.studentRecordsByStandard(organizationId, standardId, academicYearId);
    return ApiResponseDto.success("Students retrieved successfully", data)
        .withExtra("count", data.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<StudentResponseDto> getById(Integer organizationId, Integer id) {
    return ApiResponseDto.success(
        "Student retrieved successfully", studentMap(requireStudent(organizationId, id)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<StudentResponseDto> getByEmail(Integer organizationId, String email) {
    Student student =
        studentRepository
            .findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, email)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    return ApiResponseDto.success("Student retrieved successfully", studentMap(student));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<StudentResponseDto> getByRollNumber(
      Integer organizationId, String rollNumber) {
    Student student =
        studentRepository
            .findFirstByOrganization_IdAndRollNumberIgnoreCase(organizationId, rollNumber)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    return ApiResponseDto.success("Student retrieved successfully", studentMap(student));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StudentResponseDto>> search(Integer organizationId, String query) {
    List<StudentResponseDto> results =
        studentRepository.searchByOrganization(organizationId, query).stream()
            .map(this::studentMap)
            .toList();
    return ApiResponseDto.success("Students search completed", results)
        .withExtra("count", results.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StudentResponseDto>> byStatus(Integer organizationId, String status) {
    List<StudentResponseDto> results =
        studentRepository
            .findAllByOrganization_IdAndStatusIgnoreCase(organizationId, status)
            .stream()
            .map(this::studentMap)
            .toList();
    return ApiResponseDto.success("Students retrieved successfully", results)
        .withExtra("count", results.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<CountResponseDto> activeCount(Integer organizationId) {
    long count = studentRepository.countByOrganization_IdAndStatus(organizationId, "ACTIVE");
    return ApiResponseDto.success("Active students count retrieved", new CountResponseDto(count));
  }

  @Transactional(readOnly = true)
  public Integer currentStandardId(Integer organizationId) {
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active academic year found");
    return standardRepository
        .findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId)
        .stream()
        .map(com.ellifo.backend.entity.Standard::getId)
        .findFirst()
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No standard is configured for the current academic year"));
  }

  @Transactional
  public ApiResponseDto<StudentPhotoResponseDto> uploadPhoto(
      Integer organizationId, Integer id, MultipartFile file) {
    Student student = requireStudent(organizationId, id);
    if (file == null || file.isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file uploaded");
    if (file.getSize() > 5L * 1024 * 1024)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo must be 5 MB or smaller");
    String filename = assetStorageService.store(organizationId, "student-" + id, file);
    String url = "/api/students/" + id + "/photo/" + filename;
    student.setProfileImage(url);
    student.setPhotoUrl(url);
    student.setUpdatedAt(Instant.now());
    studentRepository.save(student);
    return ApiResponseDto.success("Photo uploaded successfully", new StudentPhotoResponseDto(url));
  }

  @Transactional(readOnly = true)
  public org.springframework.core.io.Resource photo(
      Integer organizationId, Integer id, String filename) {
    requireStudent(organizationId, id);
    return assetStorageService.load(organizationId, "student-" + id, filename);
  }

  @Transactional
  public ApiResponseDto<StudentResponseDto> create(
      Integer organizationId, StudentRequestDto input) {
    Student student = new Student();
    student.setOrganization(
        organizationService
            .findActive(organizationId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
    applyFields(student, input);
    if (student.getAdmissionDate() == null) student.setAdmissionDate(LocalDate.now());
    student.setStatus(student.getStatus() == null ? "ACTIVE" : student.getStatus());
    student.setActive(!"LEFT".equalsIgnoreCase(student.getStatus()));
    student.setCreatedAt(Instant.now());
    student.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Student created successfully", studentMap(studentRepository.save(student)));
  }

  @Transactional
  public ApiResponseDto<StudentResponseDto> update(
      Integer organizationId, Integer id, StudentRequestDto input) {
    Student student = requireStudent(organizationId, id);
    applyFields(student, input);
    student.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Student updated successfully", studentMap(studentRepository.save(student)));
  }

  @Transactional
  public ApiResponseDto<StudentResponseDto> markLeft(
      Integer organizationId, Integer id, LocalDate leavingDate, String reason) {
    Student student = requireStudent(organizationId, id);
    if (student.getExtraData() == null) student.setExtraData(new LinkedHashMap<>());
    student.getExtraData().put("leaving_date", leavingDate.toString());
    if (reason != null) student.getExtraData().put("leaving_reason", reason);
    student.setStatus("LEFT");
    student.setActive(false);
    student.setUpdatedAt(Instant.now());
    return ApiResponseDto.success(
        "Student marked as left", studentMap(studentRepository.save(student)));
  }

  @Transactional
  public ApiResponseDto<IdResponseDto> delete(Integer organizationId, Integer id) {
    Student student = requireStudent(organizationId, id);
    studentStandardRepository.deleteAllByOrganization_IdAndStudent_Id(organizationId, id);
    studentRepository.delete(student);
    return ApiResponseDto.success("Student deleted successfully", new IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<StudentMoveResponseDto> moveClass(
      Integer organizationId, Integer studentId, Integer newStandardId) {
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active academic year found");
    Student student = requireStudent(organizationId, studentId);
    var target =
        standardRepository
            .findByIdAndOrganization_Id(newStandardId, organizationId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Target standard not found"));
    StudentStandard old =
        studentStandardRepository
            .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(studentId, organizationId, yearId)
            .orElse(null);
    if (old != null && old.getStandard().getId().equals(newStandardId))
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Student is already assigned to this standard");
    StandardSummaryDto previous = old == null ? null : standardSummary(old.getStandard());
    if (old != null) studentStandardRepository.delete(old);
    StudentStandard mapping = new StudentStandard();
    mapping.setStudent(student);
    mapping.setStandard(target);
    mapping.setAcademicYear(
        academicYearService.findInOrganization(yearId, organizationId).orElseThrow());
    mapping.setOrganization(student.getOrganization());
    mapping.setCreatedAt(Instant.now());
    mapping.setUpdatedAt(Instant.now());
    studentStandardRepository.save(mapping);
    student.setClassName(target.getClassName());
    student.setSection(target.getSection());
    student.setStream(target.getStream());
    student.setUpdatedAt(Instant.now());
    studentRepository.save(student);
    StudentMoveResponseDto data = new StudentMoveResponseDto(
        studentId, student.getFirstName() + " " + student.getLastName(), yearId,
        previous, standardSummary(target), mapping.getId());
    return ApiResponseDto.success("Student moved to class successfully", data);
  }

  @Transactional
  public ApiResponseDto<BulkStudentMoveResponseDto> moveClassBulk(
      Integer organizationId, List<Integer> studentIds, Integer newStandardId) {
    List<Integer> uniqueIds = studentIds.stream().filter(Objects::nonNull).distinct().toList();
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active academic year found");
    Standard target = standardRepository.findByIdAndOrganization_Id(newStandardId, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target standard not found"));
    AcademicYear year = academicYearService.findInOrganization(yearId, organizationId).orElseThrow();
    Map<Integer, Student> studentsById = studentRepository.findAllByOrganization_IdAndIdIn(organizationId, uniqueIds)
        .stream().collect(java.util.stream.Collectors.toMap(Student::getId, student -> student));
    Map<Integer, StudentStandard> currentByStudent = studentStandardRepository
        .findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(uniqueIds, organizationId, yearId)
        .stream().collect(java.util.stream.Collectors.toMap(row -> row.getStudent().getId(), row -> row, (a, b) -> a));
    BulkClassMovePlan plan = planBulkClassMove(
        uniqueIds, studentsById, currentByStudent, target, newStandardId, year, yearId);
    return persistBulkClassMove(plan);
  }

  /** Builds target enrollment rows and records students that cannot move. */
  private BulkClassMovePlan planBulkClassMove(
      List<Integer> studentIds,
      Map<Integer, Student> studentsById,
      Map<Integer, StudentStandard> currentByStudent,
      Standard target,
      Integer targetStandardId,
      AcademicYear year,
      Integer yearId) {
    List<StudentMoveResponseDto> moved = new ArrayList<>();
    List<StudentMoveFailureDto> failed = new ArrayList<>();
    List<StudentStandard> oldMappings = new ArrayList<>();
    List<StudentStandard> newMappings = new ArrayList<>();
    List<Student> changedStudents = new ArrayList<>();
    Instant now = Instant.now();
    for (Integer id : studentIds) {
      Student student = studentsById.get(id);
      if (student == null) {
        failed.add(new StudentMoveFailureDto(id, "Student not found"));
        continue;
      }
      StudentStandard old = currentByStudent.get(id);
      if (old != null && Objects.equals(old.getStandard().getId(), targetStandardId)) {
        failed.add(new StudentMoveFailureDto(id, "Student is already assigned to this standard"));
        continue;
      }
      if (old != null) oldMappings.add(old);
      StudentStandard mapping = new StudentStandard();
      mapping.setStudent(student); mapping.setStandard(target); mapping.setAcademicYear(year);
      mapping.setOrganization(student.getOrganization()); mapping.setCreatedAt(now); mapping.setUpdatedAt(now);
      newMappings.add(mapping);
      student.setClassName(target.getClassName()); student.setSection(target.getSection());
      student.setStream(target.getStream()); student.setUpdatedAt(now);
      changedStudents.add(student);
      moved.add(new StudentMoveResponseDto(
          id, student.getFirstName() + " " + student.getLastName(), yearId,
          old == null ? null : standardSummary(old.getStandard()), standardSummary(target), null));
    }
    return new BulkClassMovePlan(moved, failed, oldMappings, newMappings, changedStudents);
  }

  /** Persists all prepared enrollment changes as batches and attaches generated mapping IDs. */
  private ApiResponseDto<BulkStudentMoveResponseDto> persistBulkClassMove(BulkClassMovePlan plan) {
    studentStandardRepository.deleteAll(plan.oldMappings());
    List<StudentStandard> savedMappings = studentStandardRepository.saveAll(plan.newMappings());
    studentRepository.saveAll(plan.changedStudents());
    for (int index = 0; index < plan.moved().size(); index++) {
      StudentMoveResponseDto moved = plan.moved().get(index);
      plan.moved().set(index, new StudentMoveResponseDto(
          moved.studentId(), moved.studentName(), moved.academicYearId(), moved.previousStandard(),
          moved.newStandard(), savedMappings.get(index).getId()));
    }
    return ApiResponseDto.success(
        "Bulk student class move completed",
        new BulkStudentMoveResponseDto(
            plan.moved(), plan.failed(), plan.moved().size(), plan.failed().size()));
  }

  private record BulkClassMovePlan(
      List<StudentMoveResponseDto> moved,
      List<StudentMoveFailureDto> failed,
      List<StudentStandard> oldMappings,
      List<StudentStandard> newMappings,
      List<Student> changedStudents) {}

  private Student requireStudent(Integer organizationId, Integer id) {
    return studentRepository
        .findByIdAndOrganization_Id(id, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
  }

  private StudentResponseDto studentMap(Student student) {
    return new StudentResponseDto(
        student.getId(), student.getFirstName(), student.getMiddleName(), student.getLastName(),
        student.getEmail(), student.getPhone(), student.getAlternatePhone(), student.getDateOfBirth(),
        student.getGender(), student.getBloodGroup(), student.getAddress(), student.getCity(),
        student.getState(), student.getPostalCode(), student.getCountry(), student.getParentName(),
        student.getParentPhone(), student.getParentEmail(), student.getRollNumber(),
        student.getRegistrationNumber(), student.getClassName(), student.getSection(),
        student.getStream(), student.getAdmissionDate(), student.getAdmissionNumber(),
        student.getEnrollmentId(), student.getPhotoUrl(), student.getProfileImage(),
        student.getRemarks(), student.getStatus(), student.getActive(),
        student.getOrganization().getId(), student.getExtraData());
  }

  private StandardSummaryDto standardSummary(com.ellifo.backend.entity.Standard standard) {
    return new StandardSummaryDto(
        standard.getId(), standard.getClassName(), standard.getSection(), standard.getStream());
  }

  private void applyFields(Student s, StudentRequestDto data) {
    if (data.getFirstName() != null) s.setFirstName(data.getFirstName().trim());
    if (data.getMiddleName() != null) s.setMiddleName(data.getMiddleName().trim());
    if (data.getLastName() != null) s.setLastName(data.getLastName().trim());
    if (data.getEmail() != null) s.setEmail(data.getEmail().trim());
    if (data.getPhone() != null) s.setPhone(data.getPhone().trim());
    if (data.getAlternatePhone() != null) s.setAlternatePhone(data.getAlternatePhone().trim());
    if (data.getGender() != null) s.setGender(data.getGender().trim());
    if (data.getBloodGroup() != null) s.setBloodGroup(data.getBloodGroup().trim());
    if (data.getAddress() != null) s.setAddress(data.getAddress().trim());
    if (data.getCity() != null) s.setCity(data.getCity().trim());
    if (data.getState() != null) s.setState(data.getState().trim());
    if (data.getPostalCode() != null) s.setPostalCode(data.getPostalCode().trim());
    if (data.getCountry() != null) s.setCountry(data.getCountry().trim());
    if (data.getParentName() != null) s.setParentName(data.getParentName().trim());
    if (data.getParentPhone() != null) s.setParentPhone(data.getParentPhone().trim());
    if (data.getParentEmail() != null) s.setParentEmail(data.getParentEmail().trim());
    if (data.getParentOccupation() != null) s.setParentOccupation(data.getParentOccupation().trim());
    if (data.getRollNumber() != null) s.setRollNumber(data.getRollNumber().trim());
    if (data.getRegistrationNumber() != null) s.setRegistrationNumber(data.getRegistrationNumber().trim());
    if (data.getClassName() != null) s.setClassName(data.getClassName().trim());
    if (data.getSection() != null) s.setSection(data.getSection().trim());
    if (data.getStream() != null) s.setStream(data.getStream().trim());
    if (data.getAdmissionNumber() != null) s.setAdmissionNumber(data.getAdmissionNumber().trim());
    if (data.getEnrollmentId() != null) s.setEnrollmentId(data.getEnrollmentId().trim());
    if (data.getRemarks() != null) s.setRemarks(data.getRemarks().trim());
    if (data.getStatus() != null) s.setStatus(data.getStatus().trim());
    if (data.getDateOfBirth() != null) s.setDateOfBirth(data.getDateOfBirth());
    if (data.getAdmissionDate() != null) s.setAdmissionDate(data.getAdmissionDate());
  }

}
