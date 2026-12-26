package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.dto.StandardResponseDto;
import com.ellifo.backend.dto.UserListItemResponseDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StandardService;
import com.ellifo.backend.service.UserService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class TimetablePageController {
  private final CurrentUserService currentUserService;
  private final StandardService standardService;
  private final UserService userService;

  public TimetablePageController(CurrentUserService currentUserService, StandardService standardService,
      UserService userService) {
    this.currentUserService = currentUserService;
    this.standardService = standardService;
    this.userService = userService;
  }

  @GetMapping(value = {"/timetable", "/timetable/class", "/lecture-timetable"}, produces = MediaType.TEXT_HTML_VALUE)
  public String timetable(Authentication authentication, Model model,
      @RequestParam(name = "date", required = false) String date,
      jakarta.servlet.http.HttpServletRequest request) {
    if (!(authentication instanceof JwtAuthenticationToken jwt) || !authentication.isAuthenticated())
      return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    Integer organizationId = currentUserService.organizationId(authentication);
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    List<UserListItemResponseDto> teachers = userService.listByOrganization(organizationId).data().stream()
        .filter(UserListItemResponseDto::active)
        .filter(user -> user.role() != null && user.role().equalsIgnoreCase("TEACHER"))
        .toList();
    String path = request.getRequestURI();
    boolean lectureMode = "/lecture-timetable".equals(path);
    model.addAttribute("pageTitle", lectureMode ? "Lecture Timetable" : "Class Timetable");
    model.addAttribute("pageSubtitle", lectureMode
        ? "Schedule dated lectures and manage day-specific changes"
        : "Build and manage the weekly class schedule");
    model.addAttribute("classes", classes);
    model.addAttribute("teachers", teachers);
    model.addAttribute("academicYearId", currentUserService.academicYearId());
    model.addAttribute("lectureMode", lectureMode);
    model.addAttribute("selectedDate", date == null ? "" : date);
    model.addAttribute("canAddTimetable", has(jwt, "ADD_TIMETABLE"));
    model.addAttribute("canEditTimetable", has(jwt, "EDIT_TIMETABLE"));
    model.addAttribute("canDeleteTimetable", has(jwt, "DELETE_TIMETABLE"));
    model.addAttribute("activeNav", "timetable");
    return "product/timetable/calendar";
  }

  private boolean has(JwtAuthenticationToken authentication, String permission) {
    if ("ADMIN".equalsIgnoreCase(authentication.getToken().getClaimAsString("role"))) return true;
    Object grants = authentication.getToken().getClaims().get("permissions");
    if (!(grants instanceof Collection<?> permissions)) return false;
    return permissions.stream().anyMatch(grant -> {
      if (grant instanceof String value) return granted(permission, value);
      if (grant instanceof Map<?, ?> map) {
        for (String key : List.of("permission", "name", "key"))
          if (granted(permission, String.valueOf(map.get(key)))) return true;
      }
      return false;
    });
  }

  private boolean granted(String permission, String value) {
    String normalized = value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT);
    return permission.equalsIgnoreCase(normalized)
        || normalized.equals(permission + "_CLASS_SCOPE")
        || normalized.equals(permission + "_SUBJECT_SCOPE")
        || normalized.equals(permission + "_OWN_SCOPE");
  }
}
