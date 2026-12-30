package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.dto.TeacherLeaveFilterDto;
import com.ellifo.backend.service.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller handling teacher profile and leave management UI page entry points.
 * Interacts directly with domain services without controller dependencies.
 */
@Controller
@RequiredArgsConstructor
public class TeacherWebController {

  private final StandardService standardService;
  private final SubjectService subjectService;
  private final TeacherStandardSubjectService assignmentService;
  private final CurrentUserService currentUserService;
  private final UserService userService;
  private final TeacherLeaveService teacherLeaveService;

  @GetMapping(value = "/teachers", produces = MediaType.TEXT_HTML_VALUE)
  public String teachers(Authentication authentication, Model model) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    Integer organizationId = currentUserService.organizationId();

    List<Map<String, Object>> rawList = userService.listByOrganization(organizationId).data().stream()
        .map(user -> {
          Map<String, Object> row = new LinkedHashMap<String, Object>();
          row.put("id", user.id());
          row.put("first_name", user.firstName());
          row.put("last_name", user.lastName());
          row.put("email", user.email());
          row.put("phone", user.phone());
          row.put("role", user.role());
          row.put("active", user.active());
          row.put("digital_signature_url", user.digitalSignature());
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

  @GetMapping(value = "/teacher-leaves", produces = MediaType.TEXT_HTML_VALUE)
  public String teacherLeaves(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    model.addAttribute("pageTitle", "Teacher Leaves");
    model.addAttribute("pageSubtitle", "Apply and approve teacher leave requests");
    model.addAttribute("leaves", teacherLeaveService.list(new TeacherLeaveFilterDto(null, null, null, null, null, null, null, null, null, null), currentUserService.academicYearId(), false).data());
    model.addAttribute("summary", teacherLeaveService.summary(null, currentUserService.academicYearId(), false).data());
    return "product/teacher-leaves/teacher-leaves";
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
