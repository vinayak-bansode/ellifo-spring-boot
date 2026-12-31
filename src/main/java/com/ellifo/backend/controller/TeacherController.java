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

  @GetMapping(value = {"", "/", "/list"}, produces = MediaType.APPLICATION_JSON_VALUE)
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
