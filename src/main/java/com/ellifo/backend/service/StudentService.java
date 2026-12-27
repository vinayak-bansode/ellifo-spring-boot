package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StudentRequestDto;
import com.ellifo.backend.dto.StudentStandardQueryDto;
import com.ellifo.backend.dto.StudentResponseDto;
import com.ellifo.backend.dto.BulkStudentMoveResponseDto;
import com.ellifo.backend.dto.StandardSummaryDto;
import com.ellifo.backend.dto.StudentMoveFailureDto;
import com.ellifo.backend.dto.StudentMoveResponseDto;
import com.ellifo.backend.dto.StudentStandardListItemDto;
import com.ellifo.backend.dto.StudentPhotoResponseDto;
import com.ellifo.backend.dto.CountResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.dto.StudentStandardListItemDto;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.entity.Organization;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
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
  private final EntityManager entityManager;
  private final OrganizationAssetStorageService assetStorageService;
  private final CurrentUserService currentUserService;
  private final AccessibleDataService accessibleDataService;
  private final TeacherStandardSubjectRepository teacherAssignments;
  private final PermissionEvaluator permissionEvaluator;

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StudentResponseDto>> listByOrganization(
      Integer organizationId,
      Authentication authentication,
      Integer page,
      Integer limit,
      String search,
      String sortBy,
      String sortOrder) {
    List<Student> students = visibleStudents(organizationId, authentication);
    if (search != null && !search.isBlank()) {
      String query = search.trim().toLowerCase(Locale.ROOT);
      students =
          students.stream()
              .filter(student -> studentMatchesSearch(student, query))
              .toList();
    }
    students = sortStudents(students, sortBy, sortOrder);
    int total = students.size();
    List<Student> pageRows = pageRows(students, page, limit);
    List<StudentResponseDto> data = pageRows.stream().map(this::studentMap).toList();
    ApiResponseDto<List<StudentResponseDto>> response =
        ApiResponseDto.success("Students retrieved successfully", data)
            .withExtra("count", data.size());
    return isPaginated(page, limit)
        ? response.withExtra("pagination", pagination(page, limit, total))
        : response;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<StudentStandardListItemDto>> listByStandard(
      Integer organizationId, Authentication authentication, StudentStandardQueryDto request) {
    Integer standardId = request.getStandardId();
    List<Integer> visibleStandards = visibleStandardIds(organizationId, authentication);
    if (visibleStandards != null && !visibleStandards.contains(standardId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
    }
    Integer academicYearId = request.getAcademicYearId();
    List<StudentStandardListItemDto> data =
        importExportService.studentRecordsByStandard(organizationId, standardId, academicYearId);
    if (request.getSearch() != null && !request.getSearch().isBlank()) {
      String query = request.getSearch().trim().toLowerCase(Locale.ROOT);
      data =
          data.stream()
              .filter(
                  student ->
                      contains(student.firstName(), query)
                          || contains(student.lastName(), query)
                          || contains(student.email(), query)
                          || contains(student.rollNumber(), query)
                          || contains(student.phone(), query))
              .toList();
    }
    data = sortStandardStudents(data, request.getSortBy(), request.getSortOrder());
    int total = data.size();
    data = pageRows(data, request.getPage(), request.getLimit());
    ApiResponseDto<List<StudentStandardListItemDto>> response =
        ApiResponseDto.success("Students retrieved successfully", data)
            .withExtra("count", data.size());
    return isPaginated(request.getPage(), request.getLimit())
        ? response.withExtra(
            "pagination", pagination(request.getPage(), request.getLimit(), total))
        : response;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<StudentResponseDto> getById(
      Integer organizationId, Integer id, Authentication authentication) {
    Student student = requireVisibleStudent(organizationId, id, authentication);
    return ApiResponseDto.success(
        "Student retrieved successfully", studentMap(student));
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
      Integer organizationId, Integer id, MultipartFile file, Authentication authentication) {
    Student student = requireVisibleStudent(organizationId, id, authentication);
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
      Integer organizationId, Integer id, String filename, Authentication authentication) {
    requireVisibleStudent(organizationId, id, authentication);
    return assetStorageService.load(organizationId, "student-" + id, filename);
  }

  @Transactional
  public ApiResponseDto<StudentResponseDto> create(
      Integer organizationId, StudentRequestDto input) {
    Integer standardId = input.getStandardId();
    validateStudentWriteScope("ADD", standardId);
    Student student = new Student();
    student.setOrganization(entityManager.getReference(Organization.class, organizationId));
    applyFields(student, input);
    // Flutter treats phone as optional, while the deployed students table keeps
    // this column NOT NULL. Persist an empty value when no phone was supplied.
    if (student.getPhone() == null) student.setPhone("");
    if (student.getAdmissionDate() == null) student.setAdmissionDate(LocalDate.now());
    student.setStatus(student.getStatus() == null ? "ACTIVE" : student.getStatus());
    student.setActive(input.getActive() != null
        ? input.getActive()
        : !"LEFT".equalsIgnoreCase(student.getStatus()));
    student.setCreatedAt(Instant.now());
    student.setUpdatedAt(Instant.now());
    Student saved = studentRepository.save(student);
    if (standardId != null) assignCurrentStandard(saved, standardId, input.getAcademicYearId());
    return ApiResponseDto.success("Student created successfully", studentMap(saved));
  }

  @Transactional
  public ApiResponseDto<StudentResponseDto> update(
      Integer organizationId, Integer id, StudentRequestDto input, Authentication authentication) {
    Student student = requireVisibleStudent(organizationId, id, authentication);
    if (input.getStandardId() != null) {
      validateStudentWriteScope("EDIT", input.getStandardId());
      assignCurrentStandard(student, input.getStandardId(), input.getAcademicYearId());
    } else {
      Integer yearId = currentUserService.academicYearId();
      Integer currentStandardId = yearId == null ? null
          : studentStandardRepository
              .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(id, organizationId, yearId)
              .map(mapping -> mapping.getStandard().getId())
              .orElse(null);
      validateStudentWriteScope("EDIT", currentStandardId);
    }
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
    StudentStandard mapping = old == null ? new StudentStandard() : old;
    mapping.setStudent(student);
    mapping.setStandard(target);
    mapping.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    mapping.setOrganization(student.getOrganization());
    if (mapping.getCreatedAt() == null) mapping.setCreatedAt(Instant.now());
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
    Map<Integer, Student> studentsById = studentRepository.findAllByOrganization_IdAndIdIn(organizationId, uniqueIds)
        .stream().collect(java.util.stream.Collectors.toMap(Student::getId, student -> student));
    Map<Integer, StudentStandard> currentByStudent = studentStandardRepository
        .findAllByStudent_IdInAndOrganization_IdAndAcademicYear_Id(uniqueIds, organizationId, yearId)
        .stream().collect(java.util.stream.Collectors.toMap(row -> row.getStudent().getId(), row -> row, (a, b) -> a));
    BulkClassMovePlan plan = planBulkClassMove(
        uniqueIds, studentsById, currentByStudent, target, newStandardId,
        entityManager.getReference(AcademicYear.class, yearId), yearId);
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
      StudentStandard mapping = old == null ? new StudentStandard() : old;
      mapping.setStudent(student); mapping.setStandard(target); mapping.setAcademicYear(year);
      mapping.setOrganization(student.getOrganization());
      if (mapping.getCreatedAt() == null) mapping.setCreatedAt(now);
      mapping.setUpdatedAt(now);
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

  private List<Student> visibleStudents(
      Integer organizationId, Authentication authentication) {
    String role = currentUserService.role();
    Integer yearId = currentUserService.academicYearId();
    if (isFamilyRole(role)) {
      User user = currentUserService.requireUser(currentUserService.userId());
      AccessibleDataService.StandardScope scope = accessibleDataService.resolve(user);
      if (scope.standardIds().isEmpty() || yearId == null) return List.of();
      List<StudentStandard> mappings =
          studentStandardRepository.findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(
              scope.standardIds(), organizationId, yearId);
      Set<Integer> familyIds = new HashSet<>(scope.studentIds());
      mappings =
          mappings.stream()
              .sorted(
                  Comparator.comparing(
                      mapping -> !familyIds.contains(mapping.getStudent().getId())))
              .toList();
      return distinctStudents(mappings);
    }

    List<Integer> standardIds = visibleStandardIds(organizationId, authentication);
    if (standardIds != null && standardIds.isEmpty()) return List.of();
    if (yearId != null) {
      List<StudentStandard> mappings =
          standardIds == null
              ? studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(
                  organizationId, yearId)
              : studentStandardRepository
                  .findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(
                      standardIds, organizationId, yearId);
      return distinctStudents(mappings);
    }
    if (standardIds == null) return studentRepository.findAllByOrganization_Id(organizationId);
    return distinctStudents(
        studentStandardRepository.findAllByOrganization_IdAndStandard_IdIn(
            organizationId, standardIds));
  }

  /** Returns null for unrestricted access and an empty list for a denied scope. */
  private List<Integer> visibleStandardIds(
      Integer organizationId, Authentication authentication) {
    if ("ADMIN".equalsIgnoreCase(currentUserService.role())) return null;
    String entityScope = permissionEvaluator.classSubjectScope(authentication, "VIEW", "STUDENT");
    if (entityScope == null || "OWN".equals(entityScope)) return List.of();
    String standardScope = permissionEvaluator.standardViewScope(authentication);
    if (standardScope == null) return List.of();

    List<Integer> entityIds =
        "ALL".equals(entityScope)
            ? null
            : assignedStandardIds(
                organizationId, "SUBJECT".equals(entityScope));
    List<Integer> capIds =
        "ALL".equals(standardScope)
            ? null
            : assignedStandardIds(organizationId, "SUBJECT".equals(standardScope));
    if (entityIds == null) return capIds;
    if (capIds == null) return entityIds;
    Set<Integer> cap = new HashSet<>(capIds);
    return entityIds.stream().filter(cap::contains).distinct().toList();
  }

  private List<Integer> assignedStandardIds(Integer organizationId, boolean subjectScope) {
    Integer yearId = currentUserService.academicYearId();
    return teacherAssignments.findForUser(currentUserService.userId(), organizationId).stream()
        .filter(
            assignment ->
                yearId == null
                    || assignment.getAcademicYear() != null
                        && yearId.equals(assignment.getAcademicYear().getId()))
        .filter(
            assignment ->
                !subjectScope || "SUBJECT_TEACHER".equalsIgnoreCase(assignment.getType()))
        .map(assignment -> assignment.getStandard() == null ? null : assignment.getStandard().getId())
        .filter(Objects::nonNull)
        .distinct()
        .toList();
  }

  private List<Student> distinctStudents(List<StudentStandard> mappings) {
    Map<Integer, Student> students = new LinkedHashMap<>();
    mappings.forEach(
        mapping -> students.putIfAbsent(mapping.getStudent().getId(), mapping.getStudent()));
    return List.copyOf(students.values());
  }

  private boolean studentMatchesSearch(Student student, String query) {
    return contains(student.getFirstName(), query)
        || contains(student.getMiddleName(), query)
        || contains(student.getLastName(), query)
        || contains(student.getEmail(), query)
        || contains(student.getRollNumber(), query)
        || contains(student.getPhone(), query)
        || contains(student.getClassName(), query);
  }

  private boolean contains(String value, String query) {
    return value != null && value.toLowerCase(Locale.ROOT).contains(query);
  }

  private List<Student> sortStudents(List<Student> students, String sortBy, String sortOrder) {
    Function<Student, String> property =
        switch (Objects.toString(sortBy, "")) {
          case "name", "firstName", "first_name" -> Student::getFirstName;
          case "lastName", "last_name" -> Student::getLastName;
          case "email" -> Student::getEmail;
          case "roll", "rollNumber", "roll_number" -> Student::getRollNumber;
          case "class" -> Student::getClassName;
          case "phone" -> Student::getPhone;
          default -> null;
        };
    Comparator<Student> comparator =
        property == null
            ? Comparator.comparing(
                Student::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            : Comparator.comparing(
                student -> Objects.toString(property.apply(student), ""),
                String.CASE_INSENSITIVE_ORDER);
    if (property != null && "desc".equalsIgnoreCase(sortOrder)) comparator = comparator.reversed();
    return students.stream().sorted(comparator).toList();
  }

  private List<StudentStandardListItemDto> sortStandardStudents(
      List<StudentStandardListItemDto> students, String sortBy, String sortOrder) {
    Function<StudentStandardListItemDto, String> property =
        switch (Objects.toString(sortBy, "")) {
          case "name", "firstName", "first_name" -> StudentStandardListItemDto::firstName;
          case "lastName", "last_name" -> StudentStandardListItemDto::lastName;
          case "email" -> StudentStandardListItemDto::email;
          case "roll", "rollNumber", "roll_number" -> StudentStandardListItemDto::rollNumber;
          case "class" -> StudentStandardListItemDto::className;
          case "phone" -> StudentStandardListItemDto::phone;
          default -> null;
        };
    if (property == null) return students;
    Comparator<StudentStandardListItemDto> comparator =
        Comparator.comparing(
            student -> Objects.toString(property.apply(student), ""),
            String.CASE_INSENSITIVE_ORDER);
    if ("desc".equalsIgnoreCase(sortOrder)) comparator = comparator.reversed();
    return students.stream().sorted(comparator).toList();
  }

  private <T> List<T> pageRows(List<T> rows, Integer page, Integer limit) {
    if (!isPaginated(page, limit)) return rows;
    long offset = (long) (page - 1) * limit;
    if (offset >= rows.size()) return List.of();
    int start = (int) offset;
    int end = (int) Math.min((long) rows.size(), offset + limit);
    return rows.subList(start, end);
  }

  private boolean isPaginated(Integer page, Integer limit) {
    return page != null && page > 0 && limit != null && limit > 0;
  }

  private Map<String, Object> pagination(Integer page, Integer limit, int total) {
    return Map.of(
        "page", page,
        "limit", limit,
        "total", total,
        "totalPages", (int) Math.ceil((double) total / limit));
  }

  private boolean isFamilyRole(String role) {
    return "STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role);
  }

  private Student requireStudent(Integer organizationId, Integer id) {
    return studentRepository
        .findByIdAndOrganization_Id(id, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
  }

  private Student requireVisibleStudent(
      Integer organizationId, Integer id, Authentication authentication) {
    Student student = requireStudent(organizationId, id);
    if (isFamilyRole(currentUserService.role())) {
      User user = currentUserService.requireUser(currentUserService.userId());
      if (!accessibleDataService.resolve(user).studentIds().contains(id)) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
      }
      return student;
    }
    List<Integer> visibleStandards = visibleStandardIds(organizationId, authentication);
    if (visibleStandards == null) return student;
    Integer yearId = currentUserService.academicYearId();
    Integer studentStandardId = yearId == null ? null
        : studentStandardRepository
            .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(id, organizationId, yearId)
            .map(mapping -> mapping.getStandard().getId())
            .orElse(null);
    if (studentStandardId == null || !visibleStandards.contains(studentStandardId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
    }
    return student;
  }

  private StudentResponseDto studentMap(Student student) {
    Integer currentYearId = currentUserService.academicYearId();
    Integer standardId = currentYearId == null ? null
        : studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
            student.getId(), student.getOrganization().getId(), currentYearId)
            .map(mapping -> mapping.getStandard().getId()).orElse(null);
    return new StudentResponseDto(
        student.getId(), student.getFirstName(), student.getMiddleName(), student.getLastName(),
        student.getEmail(), student.getPhone(), student.getAlternatePhone(), student.getDateOfBirth(),
        student.getGender(), student.getBloodGroup(), student.getAddress(), student.getCity(),
        student.getState(), student.getPostalCode(), student.getCountry(), student.getParentName(),
        student.getParentPhone(), student.getParentEmail(), student.getParentOccupation(), student.getRollNumber(),
        student.getRegistrationNumber(), student.getClassName(), student.getSection(),
        student.getStream(), student.getAdmissionDate(), student.getAdmissionNumber(),
        student.getEnrollmentId(), student.getPhotoUrl(), student.getProfileImage(),
        student.getRemarks(), student.getStatus(), student.getActive(),
        student.getOrganization().getId(), student.getExtraData(), standardId,
        student.getAadharNumber(), student.getFatherName(), student.getFatherPhone(),
        student.getFatherEmail(), student.getFatherOccupation(), student.getMotherName(),
        student.getMotherPhone(), student.getMotherEmail(), student.getMotherOccupation(),
        student.getSignatureUrl());
  }

  private void assignCurrentStandard(Student student, Integer standardId, Integer requestedYearId) {
    Integer organizationId = student.getOrganization().getId();
    Integer yearId = requestedYearId == null ? currentUserService.academicYearId() : requestedYearId;
    if (yearId == null || !yearId.equals(currentUserService.academicYearId()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Students can only be assigned to the current academic year");
    Standard standard = standardRepository.findByIdAndOrganization_Id(standardId, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    if (standard.getAcademicYear() == null || !yearId.equals(standard.getAcademicYear().getId()))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found in the current academic year");
    var existing = studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
        student.getId(), organizationId, yearId);
    if (existing.isPresent()) {
      existing.get().setStandard(standard);
      existing.get().setUpdatedAt(Instant.now());
      studentStandardRepository.save(existing.get());
      return;
    }
    StudentStandard mapping = new StudentStandard();
    mapping.setStudent(student);
    mapping.setStandard(standard);
    mapping.setAcademicYear(entityManager.getReference(AcademicYear.class, yearId));
    mapping.setOrganization(student.getOrganization());
    mapping.setCreatedAt(Instant.now());
    mapping.setUpdatedAt(Instant.now());
    studentStandardRepository.save(mapping);
  }

  private void validateStudentWriteScope(String action, Integer standardId) {
    if ("ADMIN".equalsIgnoreCase(currentUserService.role())) return;
    Authentication authentication =
        org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
    String scope = permissionEvaluator.classSubjectScope(authentication, action, "STUDENT");
    if (scope == null) throw new org.springframework.security.access.AccessDeniedException(
        "Student write scope is not granted");
    if (standardId == null) {
      if ("ALL".equals(scope)) return;
      throw new org.springframework.security.access.AccessDeniedException(
          "A class is required for scoped student writes");
    }
    Standard standard = standardRepository.findByIdAndOrganization_Id(
        standardId, currentUserService.organizationId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    Integer yearId = currentUserService.academicYearId();
    if (yearId != null && (standard.getAcademicYear() == null
        || !yearId.equals(standard.getAcademicYear().getId())))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found in the current academic year");
    boolean subjectScope = "SUBJECT".equals(scope);
    if (!"ALL".equals(scope) && !teacherAssignments.findForUser(
            currentUserService.userId(), currentUserService.organizationId()).stream()
        .filter(a -> a.getAcademicYear() != null && yearId != null
            && yearId.equals(a.getAcademicYear().getId()))
        .filter(a -> a.getStandard() != null && standardId.equals(a.getStandard().getId()))
        .anyMatch(a -> !subjectScope || "SUBJECT_TEACHER".equalsIgnoreCase(a.getType())))
      throw new org.springframework.security.access.AccessDeniedException(
          "Class is outside the caller's student scope");
    String standardScope = permissionEvaluator.standardViewScope(authentication);
    if ("ALL".equals(standardScope)) return;
    if (standardScope == null || !teacherAssignments.findForUser(
            currentUserService.userId(), currentUserService.organizationId()).stream()
        .filter(a -> a.getAcademicYear() != null && yearId != null
            && yearId.equals(a.getAcademicYear().getId()))
        .filter(a -> a.getStandard() != null && standardId.equals(a.getStandard().getId()))
        .anyMatch(a -> !"SUBJECT".equals(standardScope)
            || "SUBJECT_TEACHER".equalsIgnoreCase(a.getType())))
      throw new org.springframework.security.access.AccessDeniedException(
          "Class is outside the caller's standard access scope");
  }

  public void requireStandardViewScope(Integer organizationId, Integer standardId,
      Authentication authentication) {
    List<Integer> visibleStandards = visibleStandardIds(organizationId, authentication);
    if (visibleStandards != null && !visibleStandards.contains(standardId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
    }
  }

  public void requireStandardAddScope(Integer standardId) {
    validateStudentWriteScope("ADD", standardId);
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
    if (data.getAadharNumber() != null) s.setAadharNumber(data.getAadharNumber().trim());
    if (data.getAddress() != null) s.setAddress(data.getAddress().trim());
    if (data.getCity() != null) s.setCity(data.getCity().trim());
    if (data.getState() != null) s.setState(data.getState().trim());
    if (data.getPostalCode() != null) s.setPostalCode(data.getPostalCode().trim());
    if (data.getCountry() != null) s.setCountry(data.getCountry().trim());
    if (data.getParentName() != null) s.setParentName(data.getParentName().trim());
    if (data.getParentPhone() != null) s.setParentPhone(data.getParentPhone().trim());
    if (data.getParentEmail() != null) s.setParentEmail(data.getParentEmail().trim());
    if (data.getParentOccupation() != null) s.setParentOccupation(data.getParentOccupation().trim());
    if (data.getFatherName() != null) s.setFatherName(data.getFatherName().trim());
    if (data.getFatherPhone() != null) s.setFatherPhone(data.getFatherPhone().trim());
    if (data.getFatherEmail() != null) s.setFatherEmail(data.getFatherEmail().trim());
    if (data.getFatherOccupation() != null) s.setFatherOccupation(data.getFatherOccupation().trim());
    if (data.getMotherName() != null) s.setMotherName(data.getMotherName().trim());
    if (data.getMotherPhone() != null) s.setMotherPhone(data.getMotherPhone().trim());
    if (data.getMotherEmail() != null) s.setMotherEmail(data.getMotherEmail().trim());
    if (data.getMotherOccupation() != null) s.setMotherOccupation(data.getMotherOccupation().trim());
    if (data.getRollNumber() != null) s.setRollNumber(data.getRollNumber().trim());
    if (data.getRegistrationNumber() != null) s.setRegistrationNumber(data.getRegistrationNumber().trim());
    if (data.getClassName() != null) s.setClassName(data.getClassName().trim());
    if (data.getSection() != null) s.setSection(data.getSection().trim());
    if (data.getStream() != null) s.setStream(data.getStream().trim());
    if (data.getAdmissionNumber() != null) s.setAdmissionNumber(data.getAdmissionNumber().trim());
    if (data.getEnrollmentId() != null) s.setEnrollmentId(data.getEnrollmentId().trim());
    if (data.getRemarks() != null) s.setRemarks(data.getRemarks().trim());
    if (data.getStatus() != null) s.setStatus(data.getStatus().trim());
    if (data.getActive() != null) s.setActive(data.getActive());
    if (data.getPhotoUrl() != null) s.setPhotoUrl(data.getPhotoUrl().trim());
    if (data.getProfileImage() != null) s.setProfileImage(data.getProfileImage().trim());
    if (data.getSignatureUrl() != null) s.setSignatureUrl(data.getSignatureUrl().trim());
    if (data.getDateOfBirth() != null) s.setDateOfBirth(data.getDateOfBirth());
    if (data.getAdmissionDate() != null) s.setAdmissionDate(data.getAdmissionDate());
    if (!data.getAdditionalFields().isEmpty()) {
      Map<String, Object> extraData = s.getExtraData() == null
          ? new LinkedHashMap<>()
          : new LinkedHashMap<>(s.getExtraData());
      extraData.putAll(data.getAdditionalFields());
      s.setExtraData(extraData);
    }
  }

}
