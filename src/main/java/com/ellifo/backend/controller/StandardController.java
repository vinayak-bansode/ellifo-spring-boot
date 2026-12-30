package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class StandardController {
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final TeacherStandardSubjectService assignmentService;
  private final UserService userService;
  private final CurrentUserService currentUserService;
  private final ObjectMapper objectMapper;

  public String classes(Authentication authentication, Model model) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    Integer organizationId = currentUserService.organizationId();
    model.addAttribute("pageTitle", "Classes");
    model.addAttribute("pageSubtitle", "Class and subject setup");
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
    String role = jwtAuthentication.getToken().getClaimAsString("role");
    List<TeacherStandardSubjectResponseDto> teacherAssignments;
    if ("ADMIN".equalsIgnoreCase(role)) {
      teacherAssignments = assignmentService.listForCurrentOrganization().data();
    } else if ("STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role)) {
      Set<Integer> visibleClassIds = classes.stream()
              .map(StandardResponseDto::id).collect(java.util.stream.Collectors.toSet());
      teacherAssignments = assignmentService.listForStandards(visibleClassIds).data();
    } else {
      teacherAssignments = assignmentService.listForUser().data();
    }
    Map<Integer, List<SubjectListItemResponseDto>> subjectsByClass = new HashMap<>();
    classes.forEach(schoolClass -> subjectsByClass.put(schoolClass.id(), new java.util.ArrayList<>()));
    subjects.stream()
            .filter(subject -> subject.standardId() != null)
            .filter(subject -> subjectsByClass.containsKey(subject.standardId()))
            .forEach(subject -> subjectsByClass.get(subject.standardId()).add(subject));
    List<StandardResponseDto> classesWithSubjects = classes.stream()
            .filter(schoolClass -> !subjectsByClass.get(schoolClass.id()).isEmpty()).toList();
    Map<Integer, List<StandardResponseDto>> copySourcesByClass = new HashMap<>();
    classes.forEach(targetClass -> copySourcesByClass.put(targetClass.id(), classesWithSubjects.stream()
            .filter(sourceClass -> !sourceClass.id().equals(targetClass.id())).toList()));
    Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsByClass = new HashMap<>();
    classes.forEach(schoolClass -> assignmentsByClass.put(schoolClass.id(), new java.util.ArrayList<>()));
    teacherAssignments.stream()
            .filter(assignment -> assignment.standardId() != null)
            .filter(assignment -> assignmentsByClass.containsKey(assignment.standardId()))
            .forEach(assignment -> assignmentsByClass.get(assignment.standardId()).add(assignment));
    Map<Integer, String> classTeacherNames = new HashMap<>();
    Map<Integer, Integer> classTeacherIds = new HashMap<>();
    Map<Integer, String> classSubtitles = new HashMap<>();
    Map<Integer, Long> teacherCountsByClass = new HashMap<>();
    assignmentsByClass.forEach((classId, rows) -> {
        rows.stream().filter(TeacherStandardSubjectResponseDto::classTeacher)
                .map(TeacherStandardSubjectResponseDto::teacherName).filter(java.util.Objects::nonNull)
                .findFirst().ifPresent(name -> classTeacherNames.put(classId, name));
        rows.stream().filter(TeacherStandardSubjectResponseDto::classTeacher)
                .map(TeacherStandardSubjectResponseDto::userId).filter(java.util.Objects::nonNull)
                .findFirst().ifPresent(id -> classTeacherIds.put(classId, id));
        teacherCountsByClass.put(classId, rows.stream().map(TeacherStandardSubjectResponseDto::userId)
                .filter(java.util.Objects::nonNull).distinct().count());
    });
    classes.forEach(schoolClass -> {
        List<String> subtitleParts = new java.util.ArrayList<>();
        if (schoolClass.stream() != null && !schoolClass.stream().isBlank())
            subtitleParts.add(schoolClass.stream());
        if (schoolClass.roomName() != null && !schoolClass.roomName().isBlank())
            subtitleParts.add("Room " + schoolClass.roomName());
        subtitleParts.add(classTeacherNames.getOrDefault(schoolClass.id(), "No class teacher"));
        classSubtitles.put(schoolClass.id(), String.join(" | ", subtitleParts));
    });
    Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = new HashMap<>();
    teacherAssignments.stream().filter(assignment -> assignment.subjectId() != null)
            .forEach(assignment -> assignmentsBySubject.computeIfAbsent(
                    assignment.subjectId(), ignored -> new java.util.ArrayList<>()).add(assignment));
    Map<Integer, String> teacherNamesBySubject = new HashMap<>();
    Map<Integer, String> teacherIdsBySubject = new HashMap<>();
    assignmentsBySubject.forEach((subjectId, rows) -> {
        teacherNamesBySubject.put(subjectId, rows.stream().map(TeacherStandardSubjectResponseDto::teacherName)
                .filter(java.util.Objects::nonNull).distinct().collect(java.util.stream.Collectors.joining(", ")));
        teacherIdsBySubject.put(subjectId, rows.stream().map(TeacherStandardSubjectResponseDto::userId)
                .filter(java.util.Objects::nonNull).distinct().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(",")));
    });
    Map<String, Long> streamCounts = new LinkedHashMap<>();
    classes.stream().map(StandardResponseDto::stream).filter(stream -> stream != null && !stream.isBlank())
            .distinct().sorted(String.CASE_INSENSITIVE_ORDER)
            .forEach(stream -> streamCounts.put(stream,
                    classes.stream().filter(schoolClass -> stream.equalsIgnoreCase(schoolClass.stream())).count()));
    java.util.Set<Integer> subjectsWithTeacher = teacherAssignments.stream()
            .filter(assignment -> !assignment.classTeacher() && assignment.subjectId() != null)
            .map(TeacherStandardSubjectResponseDto::subjectId).collect(java.util.stream.Collectors.toSet());
    Map<Integer, Long> pendingSubjectsByClass = new HashMap<>();
    subjectsByClass.forEach((classId, subjectRows) -> pendingSubjectsByClass.put(classId,
            subjectRows.stream().filter(subject -> !subjectsWithTeacher.contains(subject.id())).count()));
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
    model.addAttribute("pendingSubjectsByClass", pendingSubjectsByClass);
    model.addAttribute("teacherNamesBySubject", teacherNamesBySubject);
    model.addAttribute("teacherIdsBySubject", teacherIdsBySubject);
    model.addAttribute("streamCounts", streamCounts);
    model.addAttribute("facultyCount", teacherAssignments.stream()
            .map(TeacherStandardSubjectResponseDto::userId).filter(java.util.Objects::nonNull).distinct().count());
    model.addAttribute("pendingTeacherCount", subjects.stream()
            .filter(subject -> !subjectsWithTeacher.contains(subject.id())).count());
    model.addAttribute("canAddClass", hasExactPermission(authentication, "ADD_STANDARD"));
    model.addAttribute("canEditClass", hasExactPermission(authentication, "EDIT_STANDARD"));
    model.addAttribute("canDeleteClass", hasExactPermission(authentication, "DELETE_STANDARD"));
    model.addAttribute("canAddSubject", hasExactPermission(authentication, "ADD_SUBJECT"));
    model.addAttribute("canEditSubject", hasExactPermission(authentication, "EDIT_SUBJECT"));
    model.addAttribute("canDeleteSubject", hasExactPermission(authentication, "DELETE_SUBJECT"));
    model.addAttribute("canAssignTeacher", hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
    model.addAttribute("canManageSubject", hasExactPermission(authentication, "ADD_SUBJECT")
            || hasExactPermission(authentication, "EDIT_SUBJECT")
            || hasExactPermission(authentication, "DELETE_SUBJECT")
            || hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
    model.addAttribute("activeTeachers", userService.listByOrganization(organizationId).data().stream()
            .filter(UserListItemResponseDto::active)
            .sorted(java.util.Comparator.comparing(user -> firstNonBlank(
                    user.firstName() + " " + user.lastName(), "Teacher " + user.id()),
                    String.CASE_INSENSITIVE_ORDER))
            .toList());
    model.addAttribute("canAssignClassTeacher", hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));
    model.addAttribute("canAddStudent", hasExactPermission(authentication, "ADD_STUDENT"));
    model.addAttribute("canViewStudents", hasExactPermission(authentication, "VIEW_STUDENT"));
    return "product/classes/classes";
  }

  @GetMapping("/standards/setup-templates")
  @ResponseBody
  public ApiResponseDto<?> setupTemplates() throws java.io.IOException {
    try (var input = new ClassPathResource("class-setup-templates.json").getInputStream()) {
      return ApiResponseDto.success(objectMapper.readTree(input));
    }
  }

  @PostMapping("/standards/setup")
  @ResponseBody
  @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.OK)
  @com.ellifo.backend.security.RequiresPermission("ADD_STANDARD")
  @com.ellifo.backend.security.RequiresRole({"ADMIN"})
  public ApiResponseDto<?> setup(@RequestBody java.util.Map<String, Object> body) {
    Object rawClasses = body.get("classes");
    if (!(rawClasses instanceof java.util.List<?> classes)) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Select at least one class to create");
    }
    return standardService.applySetup(classes);
  }

  @GetMapping("/standards/list")
  @ResponseBody
  public ApiResponseDto<?> list(Authentication auth) {
    return standardService.listForUser(Integer.valueOf(auth.getName()));
  }

  @PostMapping("/standards/create")
  @ResponseBody
  public ApiResponseDto<?> create(Authentication auth, @jakarta.validation.Valid @RequestBody StandardRequestDto request) {
    return standardService.createForUser(Integer.valueOf(auth.getName()), request);
  }

  @PutMapping("/standards/{id}")
  @ResponseBody
  public ApiResponseDto<?> update(
      Authentication auth, @PathVariable Integer id, @jakarta.validation.Valid @RequestBody StandardRequestDto request) {
    return standardService.updateForUser(Integer.valueOf(auth.getName()), id, request);
  }

  @DeleteMapping("/standards/{id}")
  @ResponseBody
  public ApiResponseDto<?> delete(Authentication auth, @PathVariable Integer id) {
    return standardService.deleteForUser(Integer.valueOf(auth.getName()), id);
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
