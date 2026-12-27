package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/teachers")
@RequiredArgsConstructor
public class TeacherController {
  private final TeacherManagementService service;
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final TeacherStandardSubjectService assignmentService;
  private final CurrentUserService currentUserService;
  private final UserService userService;

  public String teachersPage(Authentication authentication, Model model) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    Integer organizationId = currentUserService.organizationId();

    // The Flutter team directory includes every staff role. TeacherManagementService.list()
    // intentionally only returns TEACHER profiles, so use the organization staff list here.
    List<Map<String, Object>> rawList = userService.listByOrganization(organizationId).data().stream()
        .map(user -> {
          Map<String, Object> row = new LinkedHashMap<>();
          row.put("id", user.id());
          row.put("first_name", user.firstName());
          row.put("last_name", user.lastName());
          row.put("email", user.email());
          row.put("phone", user.phone());
          row.put("role", user.role());
          row.put("active", user.active());
          return row;
        })
        .toList();
    model.addAttribute("teachers", rawList);

    long activeCount = rawList.stream().filter(t -> Boolean.TRUE.equals(t.get("active"))).count();
    long adminCount = rawList.stream().filter(t -> "ADMIN".equalsIgnoreCase(String.valueOf(t.get("role")))).count();
    long facultyCount = rawList.stream().filter(t -> "TEACHER".equalsIgnoreCase(String.valueOf(t.get("role")))).count();

    model.addAttribute("totalCount", rawList.size());
    model.addAttribute("activeCount", activeCount);
    model.addAttribute("adminCount", adminCount);
    model.addAttribute("facultyCount", facultyCount);

    model.addAttribute("classes", standardService.listForUser(userId).data());
    model.addAttribute("subjects", subjectService.listByOrganization(organizationId).data());
    model.addAttribute("teacherAssignments", assignmentService.listForCurrentOrganization().data());

    model.addAttribute("canAddTeacher", hasExactPermission(authentication, "ADD_USER") || hasExactPermission(authentication, "ADD_TEACHER"));
    model.addAttribute("canEditTeacher", hasExactPermission(authentication, "EDIT_USER") || hasExactPermission(authentication, "EDIT_TEACHER"));
    model.addAttribute("canDeleteTeacher", hasExactPermission(authentication, "DELETE_USER") || hasExactPermission(authentication, "DELETE_TEACHER"));
    model.addAttribute("canAssignTeacher", hasExactPermission(authentication, "ADD_TEACHER_ASSIGNMENT"));

    return "product/teachers/teachers";
  }

  @GetMapping(value = "/list", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("VIEW_TEACHER")
  public ApiResponseDto<?> list() {
    return service.list();
  }

  @GetMapping("/{userId}")
  @ResponseBody
  public ApiResponseDto<?> get(@PathVariable Integer userId) {
    if (!userId.equals(service.currentUserId())) return service.get(userId, true);
    return service.get(userId, false);
  }

  @PutMapping("/{userId}")
  @ResponseBody
  @RequiresPermission("EDIT_TEACHER")
  public ApiResponseDto<?> update(
      @PathVariable Integer userId, @jakarta.validation.Valid @RequestBody TeacherRequestDto body) {
    return service.update(userId, body);
  }

  @PostMapping("/{userId}/exit")
  @ResponseBody
  @RequiresPermission("DELETE_TEACHER")
  public ApiResponseDto<?> exit(
      @PathVariable Integer userId, @jakarta.validation.Valid @RequestBody(required = false) TeacherRequestDto body) {
    return service.exit(userId, body == null ? new TeacherRequestDto() : body);
  }

  @PostMapping("/{userId}/rejoin")
  @ResponseBody
  @RequiresPermission("EDIT_TEACHER")
  public ApiResponseDto<?> rejoin(@PathVariable Integer userId) {
    return service.rejoin(userId);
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
}
