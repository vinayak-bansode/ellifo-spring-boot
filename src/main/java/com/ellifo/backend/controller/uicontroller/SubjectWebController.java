package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.service.*;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/**
 * Controller handling Class and Subject management UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class SubjectWebController {

  private final StandardService standardService;
  private final StudentService studentService;
  private final SubjectService subjectService;
  private final TeacherStandardSubjectService assignmentService;
  private final UserService userService;
  private final CurrentUserService currentUserService;
  private final SubjectExportService subjectExportService;
  private final PermissionEvaluator permissionEvaluator;
  private final StudentRepository studentRepository;
  private final StudentStandardRepository studentStandardRepository;

  @GetMapping(value = "/classes", produces = MediaType.TEXT_HTML_VALUE)
  public String classes(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";

    Integer userId = Integer.valueOf(authentication.getName());
    Integer organizationId = currentUserService.organizationId();

    model.addAttribute("classDetail", false);
    model.addAttribute("pageTitle", "Classes");
    model.addAttribute("pageSubtitle", "Class and subject setup");

    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
    List<TeacherStandardSubjectResponseDto> teacherAssignments = fetchTeacherAssignments(authentication, classes);

    Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass = groupSubjectsByClass(classes, subjects);
    Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsByClass = groupAssignmentsByClass(classes, teacherAssignments);

    populateClassModelAttributes(model, authentication, organizationId, classes, subjects, teacherAssignments, subjectsByClass, assignmentsByClass);
    return "product/classes/classes";
  }

  @GetMapping(value = "/classes/{classId}", produces = MediaType.TEXT_HTML_VALUE)
  public String classDetails(Authentication authentication, @PathVariable Integer classId, Model model) {
    String view = classes(authentication, model);
    if (view.startsWith("redirect:")) return view;
    @SuppressWarnings("unchecked")
    List<StandardResponseDto> visibleClasses = (List<StandardResponseDto>) model.getAttribute("classes");
    StandardResponseDto selected = visibleClasses.stream()
        .filter(row -> row.id().equals(classId)).findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    String title = selected.className() + (selected.section() == null || selected.section().isBlank()
        ? "" : " - " + selected.section());
    model.addAttribute("schoolClass", selected);
    model.addAttribute("classDetail", true);
    model.addAttribute("classSwitchOptions", visibleClasses);
    model.addAttribute("selectedClassId", classId);
    model.addAttribute("classes", List.of(selected));
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", "Class details, subjects, teachers, and students");
    model.addAttribute("activeNav", "classes");
    model.addAttribute("breadcrumbParent", "Classes");
    model.addAttribute("breadcrumbParentUrl", "/classes");
    model.addAttribute("breadcrumbCurrent", "Class details");
    List<StudentStandardListItemDto> students = List.of();
    if (Boolean.TRUE.equals(model.getAttribute("canViewStudents"))) {
      StudentStandardQueryDto query = new StudentStandardQueryDto();
      query.setStandardId(classId);
      query.setAcademicYearId(selected.academicYearId());
      students = studentService.listByStandard(currentUserService.organizationId(), authentication, query).data();
    }
    model.addAttribute("classStudents", students);
    @SuppressWarnings("unchecked")
    List<SubjectListItemResponseDto> subjects = (List<SubjectListItemResponseDto>) model.getAttribute("subjects");
    model.addAttribute("optionalSubjects", subjects.stream()
        .filter(subject -> classId.equals(subject.standardId()) && subject.elective()).toList());
    model.addAttribute("canManageClassElectives", permissionEvaluator.allows(authentication, "EDIT_SUBJECT", false));
    model.addAttribute("editing", false);
    model.addAttribute("student", null);
    model.addAttribute("studentId", null);
    model.addAttribute("extraFields", Map.of());
    model.addAttribute("today", java.time.LocalDate.now());
    model.addAttribute("defaultDob", "");
    model.addAttribute("sessionStartYear", java.time.LocalDate.now().getYear());
    model.addAttribute("sessionEndYear", java.time.LocalDate.now().getYear() + 1);
    model.addAttribute("studentSuccessUrl", "/classes/" + classId + "?tab=students&saved=1");
    model.addAttribute("studentCancelUrl", "/classes/" + classId + "?tab=students");
    return "product/classes/class-details";
  }

  @GetMapping(value = "/subjects/manage", produces = MediaType.TEXT_HTML_VALUE)
  public String subjects(
      Authentication authentication,
      @RequestParam(required = false) Integer classId,
      Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";

    Integer organizationId = currentUserService.organizationId();
    String role = currentUserService.role();
    boolean familyRole = "STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role);

    model.addAttribute("pageTitle", "Subjects");
    model.addAttribute("pageSubtitle", "Subjects by class and teacher");
    model.addAttribute("canExportSubjects", !familyRole);

    List<StandardResponseDto> classes = standardService.listForUser(Integer.valueOf(authentication.getName())).data();
    model.addAttribute("classes", classes);
    model.addAttribute("selectedClassId", classId == null ? "" : classId.toString());

    List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
    model.addAttribute("subjects", subjects);

    List<TeacherStandardSubjectResponseDto> teacherAssignments = fetchTeacherAssignments(authentication, classes);
    model.addAttribute("teacherAssignments", teacherAssignments);

    Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = groupAssignmentsBySubject(subjects, teacherAssignments);
    model.addAttribute("assignmentsBySubject", assignmentsBySubject);

    Map<Integer, String> teacherIdsBySubject = new HashMap<>();
    assignmentsBySubject.forEach((subjectId, rows) -> {
      if (rows != null) {
        teacherIdsBySubject.put(subjectId, rows.stream()
            .map(TeacherStandardSubjectResponseDto::userId)
            .filter(Objects::nonNull).distinct().map(String::valueOf)
            .collect(Collectors.joining(",")));
      }
    });
    subjects.forEach(subject -> teacherIdsBySubject.putIfAbsent(subject.id(), ""));
    model.addAttribute("teacherIdsBySubject", teacherIdsBySubject);

    Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass = groupSubjectsByClass(classes, subjects);
    model.addAttribute("subjectsByClass", subjectsByClass);

    List<UserListItemResponseDto> activeTeachers = fetchActiveTeachers(organizationId);
    Map<Integer, String> teacherOptions = buildTeacherOptions(activeTeachers);

    model.addAttribute("teacherOptions", teacherOptions);
    model.addAttribute("canAssignTeacher", permissionEvaluator.allows(authentication, "ADD_TEACHER_ASSIGNMENT", true));
    model.addAttribute("canDeleteAssignment", permissionEvaluator.allows(authentication, "DELETE_TEACHER_ASSIGNMENT", true));
    model.addAttribute("canAddSubject", permissionEvaluator.allows(authentication, "ADD_SUBJECT", true));
    model.addAttribute("canEditSubject", permissionEvaluator.allows(authentication, "EDIT_SUBJECT", true));
    model.addAttribute("canDeleteSubject", permissionEvaluator.allows(authentication, "DELETE_SUBJECT", true));
    return "product/subjects/subjects";
  }

  @GetMapping(value = "/subjects/manage/export", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
  public ResponseEntity<byte[]> exportSubjects(
      Authentication authentication,
      @RequestParam(required = false) Integer classId,
      @RequestParam(required = false) Integer teacherId,
      @RequestParam(required = false) String search) throws IOException {
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    String role = currentUserService.role();
    if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Subject export is not available to this role");
    }
    byte[] workbook = subjectExportService.export(
            Integer.valueOf(authentication.getName()),
            currentUserService.organizationId(),
            role,
            classId,
            teacherId,
            search);
    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=subjects.xlsx")
            .body(workbook);
  }

  // Private Helpers

  private List<TeacherStandardSubjectResponseDto> fetchTeacherAssignments(
      Authentication authentication, List<StandardResponseDto> classes) {
    String role = currentUserService.role();
    String viewScope = permissionEvaluator.standardViewScope(authentication);
    boolean fullScope = "ADMIN".equalsIgnoreCase(role)
        || "ALL".equals(viewScope)
        || permissionEvaluator.allows(authentication, "VIEW_STANDARD", true);

    if (fullScope) {
      return assignmentService.listForCurrentOrganization().data();
    } else if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role)) {
      Set<Integer> visibleClassIds = classes.stream()
          .map(StandardResponseDto::id).collect(Collectors.toSet());
      return assignmentService.listForStandards(visibleClassIds).data();
    } else {
      return assignmentService.listForUser().data();
    }
  }

  private List<UserListItemResponseDto> fetchActiveTeachers(Integer organizationId) {
    return userService.listByOrganization(organizationId).data().stream()
        .filter(UserListItemResponseDto::active)
        .sorted(Comparator.comparing(user -> firstNonBlank(
            user.firstName() + " " + user.lastName(), "Teacher " + user.id()),
            String.CASE_INSENSITIVE_ORDER))
        .toList();
  }

  private Map<Integer, String> buildTeacherOptions(List<UserListItemResponseDto> activeTeachers) {
    Map<Integer, String> teacherOptions = new LinkedHashMap<>();
    activeTeachers.forEach(user -> teacherOptions.put(user.id(), firstNonBlank(
        user.firstName() + " " + user.lastName(), "Teacher " + user.id())));
    return teacherOptions;
  }

  private Map<Integer, List<SubjectListItemResponseDto>> groupSubjectsByClass(
      List<StandardResponseDto> classes, List<SubjectListItemResponseDto> subjects) {
    Map<Integer, List<SubjectListItemResponseDto>> map = new HashMap<>();
    classes.forEach(schoolClass -> map.put(schoolClass.id(), new ArrayList<>()));
    subjects.stream()
        .filter(subject -> subject != null && subject.standardId() != null)
        .filter(subject -> map.containsKey(subject.standardId()))
        .forEach(subject -> map.get(subject.standardId()).add(subject));
    return map;
  }

  private Map<Integer, List<TeacherStandardSubjectResponseDto>> groupAssignmentsByClass(
      List<StandardResponseDto> classes, List<TeacherStandardSubjectResponseDto> teacherAssignments) {
    Map<Integer, List<TeacherStandardSubjectResponseDto>> map = new HashMap<>();
    classes.forEach(schoolClass -> map.put(schoolClass.id(), new ArrayList<>()));
    teacherAssignments.stream()
        .filter(assignment -> assignment != null && assignment.standardId() != null)
        .filter(assignment -> map.containsKey(assignment.standardId()))
        .forEach(assignment -> map.get(assignment.standardId()).add(assignment));
    return map;
  }

  private Map<Integer, List<TeacherStandardSubjectResponseDto>> groupAssignmentsBySubject(
      List<SubjectListItemResponseDto> subjects, List<TeacherStandardSubjectResponseDto> teacherAssignments) {
    Map<Integer, List<TeacherStandardSubjectResponseDto>> map = new HashMap<>();
    teacherAssignments.forEach(assignment -> {
      if (assignment != null && assignment.subjectId() != null) {
        map.computeIfAbsent(assignment.subjectId(), ignored -> new ArrayList<>()).add(assignment);
      } else if (assignment != null && assignment.classTeacher() && assignment.standardId() != null) {
        subjects.stream().filter(subject -> subject != null && assignment.standardId().equals(subject.standardId()))
            .forEach(subject -> map.computeIfAbsent(subject.id(), ignored -> new ArrayList<>()).add(assignment));
      }
    });
    return map;
  }

  private void populateClassModelAttributes(
      Model model,
      Authentication authentication,
      Integer organizationId,
      List<StandardResponseDto> classes,
      List<SubjectListItemResponseDto> subjects,
      List<TeacherStandardSubjectResponseDto> teacherAssignments,
      Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass,
      Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsByClass) {

    // Guarantee default entry in all maps for every class ID
    classes.forEach(schoolClass -> {
      subjectsByClass.putIfAbsent(schoolClass.id(), new ArrayList<>());
      assignmentsByClass.putIfAbsent(schoolClass.id(), new ArrayList<>());
    });

    List<StandardResponseDto> classesWithSubjects = classes.stream()
        .filter(schoolClass -> {
          List<SubjectListItemResponseDto> rows = subjectsByClass.get(schoolClass.id());
          return rows != null && !rows.isEmpty();
        }).toList();

    Map<Integer, List<StandardResponseDto>> copySourcesByClass = new HashMap<>();
    classes.forEach(targetClass -> copySourcesByClass.put(targetClass.id(), classesWithSubjects.stream()
        .filter(sourceClass -> !sourceClass.id().equals(targetClass.id())).toList()));

    Map<Integer, String> classTeacherNames = new HashMap<>();
    Map<Integer, Integer> classTeacherIds = new HashMap<>();
    Map<Integer, String> classSubtitles = new HashMap<>();
    Map<Integer, Long> teacherCountsByClass = new HashMap<>();

    assignmentsByClass.forEach((classId, rows) -> {
      if (rows != null) {
        rows.stream().filter(TeacherStandardSubjectResponseDto::classTeacher)
            .map(TeacherStandardSubjectResponseDto::teacherName).filter(Objects::nonNull)
            .findFirst().ifPresent(name -> classTeacherNames.put(classId, name));
        rows.stream().filter(TeacherStandardSubjectResponseDto::classTeacher)
            .map(TeacherStandardSubjectResponseDto::userId).filter(Objects::nonNull)
            .findFirst().ifPresent(id -> classTeacherIds.put(classId, id));
        teacherCountsByClass.put(classId, rows.stream().map(TeacherStandardSubjectResponseDto::userId)
            .filter(Objects::nonNull).distinct().count());
      }
    });

    classes.forEach(schoolClass -> {
      List<String> subtitleParts = new ArrayList<>();
      if (schoolClass.stream() != null && !schoolClass.stream().isBlank())
        subtitleParts.add(schoolClass.stream());
      if (schoolClass.roomName() != null && !schoolClass.roomName().isBlank())
        subtitleParts.add("Room " + schoolClass.roomName());
      subtitleParts.add(classTeacherNames.getOrDefault(schoolClass.id(), "No class teacher"));
      classSubtitles.put(schoolClass.id(), String.join(" | ", subtitleParts));
      teacherCountsByClass.putIfAbsent(schoolClass.id(), 0L);
    });

    Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = new HashMap<>();
    teacherAssignments.stream().filter(assignment -> assignment != null && assignment.subjectId() != null)
        .forEach(assignment -> assignmentsBySubject.computeIfAbsent(
            assignment.subjectId(), ignored -> new ArrayList<>()).add(assignment));

    Map<Integer, String> teacherNamesBySubject = new HashMap<>();
    Map<Integer, String> teacherIdsBySubject = new HashMap<>();
    assignmentsBySubject.forEach((subjectId, rows) -> {
      if (rows != null) {
        teacherNamesBySubject.put(subjectId, rows.stream().map(TeacherStandardSubjectResponseDto::teacherName)
            .filter(Objects::nonNull).distinct().collect(Collectors.joining(", ")));
        teacherIdsBySubject.put(subjectId, rows.stream().map(TeacherStandardSubjectResponseDto::userId)
            .filter(Objects::nonNull).distinct().map(String::valueOf)
            .collect(Collectors.joining(",")));
      }
    });

    Map<String, Long> streamCounts = new LinkedHashMap<>();
    classes.stream().map(StandardResponseDto::stream).filter(stream -> stream != null && !stream.isBlank())
        .distinct().sorted(String.CASE_INSENSITIVE_ORDER)
        .forEach(stream -> streamCounts.put(stream,
            classes.stream().filter(schoolClass -> stream.equalsIgnoreCase(schoolClass.stream())).count()));

    Set<Integer> subjectsWithTeacher = teacherAssignments.stream()
        .filter(assignment -> assignment != null && !assignment.classTeacher() && assignment.subjectId() != null)
        .map(TeacherStandardSubjectResponseDto::subjectId).collect(Collectors.toSet());

    Map<Integer, Long> pendingSubjectsByClass = new HashMap<>();
    classes.forEach(schoolClass -> {
      List<SubjectListItemResponseDto> subjectRows = subjectsByClass.get(schoolClass.id());
      long pending = (subjectRows == null) ? 0L : subjectRows.stream()
          .filter(subject -> subject != null && !subjectsWithTeacher.contains(subject.id())).count();
      pendingSubjectsByClass.put(schoolClass.id(), pending);
    });

    boolean canAddClass = permissionEvaluator.allows(authentication, "ADD_STANDARD", true);
    boolean canEditClass = permissionEvaluator.allows(authentication, "EDIT_STANDARD", true);
    boolean canDeleteClass = permissionEvaluator.allows(authentication, "DELETE_STANDARD", true);
    boolean canAddSubject = permissionEvaluator.allows(authentication, "ADD_SUBJECT", true);
    boolean canEditSubject = permissionEvaluator.allows(authentication, "EDIT_SUBJECT", true);
    boolean canDeleteSubject = permissionEvaluator.allows(authentication, "DELETE_SUBJECT", true);
    boolean canAssignTeacher = permissionEvaluator.allows(authentication, "ADD_TEACHER_ASSIGNMENT", true);

    Map<Integer, String> classStudentDetails = computeClassStudentDetails(organizationId, currentUserService.academicYearId(), classes);

    model.addAttribute("classes", classes);
    model.addAttribute("subjects", subjects);
    model.addAttribute("subjectsByClass", subjectsByClass);
    model.addAttribute("classesWithSubjects", classesWithSubjects);
    model.addAttribute("copySourcesByClass", copySourcesByClass);
    model.addAttribute("assignmentsByClass", assignmentsByClass);
    model.addAttribute("classTeacherNames", classTeacherNames);
    model.addAttribute("classTeacherIds", classTeacherIds);
    model.addAttribute("classSubtitles", classSubtitles);
    model.addAttribute("teacherCountsByClass", teacherCountsByClass);
    model.addAttribute("classStudentDetails", classStudentDetails);
    model.addAttribute("pendingSubjectsByClass", pendingSubjectsByClass);
    model.addAttribute("assignmentsBySubject", groupAssignmentsBySubject(subjects, teacherAssignments));
    model.addAttribute("canDeleteAssignment", permissionEvaluator.allows(authentication, "DELETE_TEACHER_ASSIGNMENT", true));
    model.addAttribute("teacherNamesBySubject", teacherNamesBySubject);
    model.addAttribute("teacherIdsBySubject", teacherIdsBySubject);
    model.addAttribute("streamCounts", streamCounts);
    model.addAttribute("facultyCount", teacherAssignments.stream()
        .map(TeacherStandardSubjectResponseDto::userId).filter(Objects::nonNull).distinct().count());
    model.addAttribute("pendingTeacherCount", subjects.stream()
        .filter(subject -> subject != null && !subjectsWithTeacher.contains(subject.id())).count());
    model.addAttribute("canAddClass", canAddClass);
    model.addAttribute("canEditClass", canEditClass);
    model.addAttribute("canDeleteClass", canDeleteClass);
    model.addAttribute("canAddSubject", canAddSubject);
    model.addAttribute("canEditSubject", canEditSubject);
    model.addAttribute("canDeleteSubject", canDeleteSubject);
    model.addAttribute("canAssignTeacher", canAssignTeacher);
    model.addAttribute("canManageSubject", canAddSubject || canEditSubject || canDeleteSubject || canAssignTeacher);
    model.addAttribute("activeTeachers", fetchActiveTeachers(organizationId));
    model.addAttribute("canAssignClassTeacher", canAssignTeacher);
    model.addAttribute("canAddStudent", permissionEvaluator.allows(authentication, "ADD_STUDENT", true));
    model.addAttribute("canViewStudents", permissionEvaluator.allows(authentication, "VIEW_STUDENT", true));
  }

  private Map<Integer, String> computeClassStudentDetails(
      Integer organizationId, Integer academicYearId, List<StandardResponseDto> classes) {
    Map<Integer, int[]> statsMap = new HashMap<>();
    List<Integer> classIds = classes.stream().map(StandardResponseDto::id).toList();
    classIds.forEach(id -> statsMap.put(id, new int[4]));

    if (classIds.isEmpty()) return Map.of();

    List<StudentStandard> mappings = academicYearId != null
        ? studentStandardRepository.findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(classIds, organizationId, academicYearId)
        : studentStandardRepository.findAllByOrganization_IdAndStandard_IdIn(organizationId, classIds);

    if (mappings == null || mappings.isEmpty()) {
      mappings = studentStandardRepository.findAllByOrganization_IdAndStandard_IdIn(organizationId, classIds);
    }

    if (mappings != null) {
      for (StudentStandard mapping : mappings) {
        if (mapping != null && mapping.getStandard() != null && mapping.getStudent() != null) {
          Integer classId = mapping.getStandard().getId();
          int[] counts = statsMap.get(classId);
          if (counts != null) {
            counts[0]++;
            String gender = Objects.toString(mapping.getStudent().getGender(), "").trim().toLowerCase();
            if (gender.contains("female") || gender.contains("girl") || gender.equals("f")) {
              counts[1]++;
            } else if (gender.contains("male") || gender.contains("boy") || gender.equals("m")) {
              counts[2]++;
            } else {
              counts[3]++;
            }
          }
        }
      }
    }

    Map<Integer, String> result = new HashMap<>();
    statsMap.forEach((classId, counts) -> {
      result.put(classId, String.format("Total : %d [ Girls - %d / Boys - %d / Other - %d ]",
          counts[0], counts[1], counts[2], counts[3]));
    });
    return result;
  }

  private static String firstNonBlank(String... values) {
    for (String value : values) {
      if (value != null && !value.isBlank()) return value;
    }
    return "";
  }
}
