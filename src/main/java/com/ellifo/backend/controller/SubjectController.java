package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.*;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/subjects")
public class SubjectController extends OrganizationScopedController {
  private final SubjectService subjectService;
  private final StandardService standardService;
  private final SubjectExportService subjectExportService;
  private final TeacherStandardSubjectService assignmentService;
  private final UserService userService;

  public SubjectController(
      CurrentUserService currentUserService,
      SubjectService subjectService,
      StandardService standardService,
      SubjectExportService subjectExportService,
      TeacherStandardSubjectService assignmentService,
      UserService userService) {
    super(currentUserService);
    this.subjectService = subjectService;
    this.standardService = standardService;
    this.subjectExportService = subjectExportService;
    this.assignmentService = assignmentService;
    this.userService = userService;
  }

  public String subjects(Authentication authentication,
                         @RequestParam(required = false) Integer classId, Model model) {
      if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return "redirect:/login";
      Integer organizationId = organizationId(authentication);
      model.addAttribute("pageTitle", "Subjects");
      model.addAttribute("pageSubtitle", "Subjects by class and teacher");
      List<StandardResponseDto> classes = standardService.listForUser(Integer.valueOf(authentication.getName())).data();
      model.addAttribute("classes", classes);
      model.addAttribute("selectedClassId", classId == null ? "" : classId.toString());
      List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
      model.addAttribute("subjects", subjects);
      String role = jwtAuthentication.getToken().getClaimAsString("role");
      boolean familyRole = "STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role);
      model.addAttribute("canExportSubjects", !familyRole);
      List<TeacherStandardSubjectResponseDto> teacherAssignments;
      if ("ADMIN".equalsIgnoreCase(role)) {
          teacherAssignments = assignmentService.listForCurrentOrganization().data();
      } else if (familyRole) {
          Set<Integer> visibleClassIds = classes.stream()
                  .map(StandardResponseDto::id).collect(java.util.stream.Collectors.toSet());
          teacherAssignments = assignmentService.listForStandards(visibleClassIds).data();
      } else {
          teacherAssignments = assignmentService.listForUser().data();
      }
      model.addAttribute("teacherAssignments", teacherAssignments);
      Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = new HashMap<>();
      teacherAssignments.forEach(assignment -> {
          if (assignment.subjectId() != null) {
              assignmentsBySubject.computeIfAbsent(assignment.subjectId(), ignored -> new java.util.ArrayList<>())
                      .add(assignment);
          } else if (assignment.classTeacher() && assignment.standardId() != null) {
              subjects.stream().filter(subject -> assignment.standardId().equals(subject.standardId()))
                      .forEach(subject -> assignmentsBySubject.computeIfAbsent(
                              subject.id(), ignored -> new java.util.ArrayList<>()).add(assignment));
          }
      });
      model.addAttribute("assignmentsBySubject", assignmentsBySubject);
      Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass = new HashMap<>();
      classes.forEach(schoolClass -> subjectsByClass.put(schoolClass.id(), new java.util.ArrayList<>()));
      subjects.stream()
              .filter(subject -> subject.standardId() != null)
              .filter(subject -> subjectsByClass.containsKey(subject.standardId()))
              .forEach(subject -> subjectsByClass.get(subject.standardId()).add(subject));
      model.addAttribute("subjectsByClass", subjectsByClass);
      Map<Integer, String> teacherIdsBySubject = new HashMap<>();
      assignmentsBySubject.forEach((subjectId, rows) -> teacherIdsBySubject.put(subjectId,
              rows.stream().map(TeacherStandardSubjectResponseDto::userId)
                      .filter(java.util.Objects::nonNull).distinct().map(String::valueOf)
                      .collect(java.util.stream.Collectors.joining(","))));
      model.addAttribute("teacherIdsBySubject", teacherIdsBySubject);
      List<UserListItemResponseDto> availableTeachers = userService.listByOrganization(organizationId).data()
              .stream().filter(UserListItemResponseDto::active)
              .sorted(java.util.Comparator.comparing(user -> firstNonBlank(
                      user.firstName() + " " + user.lastName(), "Teacher " + user.id()),
                      String.CASE_INSENSITIVE_ORDER))
              .toList();
      Map<Integer, String> teacherOptions = new LinkedHashMap<>();
      availableTeachers.forEach(user -> teacherOptions.put(user.id(), firstNonBlank(
              user.firstName() + " " + user.lastName(), "Teacher " + user.id())));
      model.addAttribute("teacherOptions", teacherOptions);
      model.addAttribute("canAssignTeacher", hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
      model.addAttribute("canDeleteAssignment", hasExactPermission(authentication, "DELETE_TEACHER_ASSIGNMENT"));
      model.addAttribute("canAddSubject", hasExactPermission(authentication, "ADD_SUBJECT"));
      model.addAttribute("canEditSubject", hasExactPermission(authentication, "EDIT_SUBJECT"));
      model.addAttribute("canDeleteSubject", hasExactPermission(authentication, "DELETE_SUBJECT"));
      return "product/subjects/subjects";
  }

  public ResponseEntity<byte[]> exportSubjects(
          Authentication authentication,
          @RequestParam(required = false) Integer classId,
          @RequestParam(required = false) Integer teacherId,
          @RequestParam(required = false) String search) throws java.io.IOException {
      if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
          throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
      }
      String role = jwtAuthentication.getToken().getClaimAsString("role");
      if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role))
          throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Subject export is not available to this role");
      byte[] workbook = subjectExportService.export(
              Integer.valueOf(authentication.getName()),
              organizationId(authentication),
              role,
              classId,
              teacherId,
              search);
      String filename = "subjects-" + java.time.LocalDate.now() + ".xlsx";
      return ResponseEntity.ok()
              .contentType(MediaType.parseMediaType(
                      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
              .header(HttpHeaders.CONTENT_DISPOSITION,
                      org.springframework.http.ContentDisposition.attachment()
                              .filename(filename).build().toString())
              .body(workbook);
  }

  @GetMapping("/list")
  @ResponseBody
  public ApiResponseDto<?> list(Authentication authentication) {
    return subjectService.listByOrganization(organizationId(authentication));
  }

  @PostMapping("/create")
  @ResponseBody
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody SubjectRequestDto request) {
    if (request.getAcademicYearId() == null) request.setAcademicYearId(academicYearId());
    return subjectService.create(request);
  }

  @PostMapping("/copy")
  @ResponseBody
  public ApiResponseDto<?> copy(@jakarta.validation.Valid @RequestBody SubjectCopyRequestDto request) {
    return subjectService.copyToStandard(request);
  }

  @PutMapping("/{id}")
  @ResponseBody
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody SubjectRequestDto request) {
    return subjectService.update(id, request);
  }

  @GetMapping("/{id}/students")
  @ResponseBody
  public ApiResponseDto<?> electiveStudents(@PathVariable Integer id) {
    return subjectService.electiveStudents(id);
  }

  @PutMapping("/{id}/students")
  @ResponseBody
  public ApiResponseDto<?> assignElectiveStudents(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody ElectiveStudentsRequestDto request) {
    return subjectService.assignElectiveStudents(id, request);
  }

  @DeleteMapping("/{id}")
  @ResponseBody
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return subjectService.delete(id);
  }

  private String firstNonBlank(String value, String fallback) {
      return value == null || value.isBlank() ? fallback : value;
  }

  private boolean hasExactPermission(Authentication authentication, String permissionName) {
      if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return false;
      Jwt jwt = jwtAuthentication.getToken();
      if ("ADMIN".equalsIgnoreCase(jwt.getClaimAsString("role"))) return true;
      Object rawPermissions = jwt.getClaims().get("permissions");
      if (!(rawPermissions instanceof Collection<?> permissions)) return false;
      return permissions.stream().anyMatch(grant -> {
          if (grant instanceof String name) return permissionName.equalsIgnoreCase(name);
          if (grant instanceof Map<?, ?> values) {
              for (String key : List.of("permission", "name", "key")) {
                  Object value = values.get(key);
                  if (value instanceof String name && permissionName.equalsIgnoreCase(name)) return true;
              }
          }
          return false;
      });
  }

  private String firstNonBlank(String first, String second, String third, String fallback) {
      for (String value : List.of(first == null ? "" : first, second == null ? "" : second,
              third == null ? "" : third)) {
          if (!value.isBlank()) return value;
      }
      return fallback;
  }
}
