package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller handling Syllabus Library and My Syllabus UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class SyllabusWebController {

  @GetMapping(value = { "/syllabus", "/syllabus-library" }, produces = MediaType.TEXT_HTML_VALUE)
  public String syllabusLibrary(HttpServletRequest request, Model model) {
    boolean student = isStudent();
    if (student) return "redirect:/my-syllabus";
    populateSyllabusModel("Syllabus library", "Browse and manage course syllabi and class assignments.", "/syllabi/mappings", request, model);
    return "product/syllabus-library/syllabus-library";
  }

  @GetMapping(value = "/syllabus-library/assignments", produces = MediaType.TEXT_HTML_VALUE)
  public String syllabusAssignments(HttpServletRequest request, Model model) {
    boolean student = isStudent();
    if (student) return "redirect:/my-syllabus";
    populateSyllabusModel("Syllabus assignments", "Assign a syllabus to classes and track course coverage.", "/syllabi/mappings", request, model);
    return "product/syllabus-library-assignments/syllabus-library-assignments";
  }

  @GetMapping(value = "/my-syllabus", produces = MediaType.TEXT_HTML_VALUE)
  public String mySyllabus(HttpServletRequest request, Model model) {
    boolean student = isStudent();
    if (!student) return "redirect:/syllabus-library";
    populateSyllabusModel("My syllabus", "View the syllabus assigned to your classes.", "/syllabi/viewer/mappings", request, model);
    return "product/my-syllabus/my-syllabus";
  }

  private void populateSyllabusModel(String title, String subtitle, String endpoint, HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", "syllabus");
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("isStudent", student);
    model.addAttribute("moduleNav", List.of());
  }

  private boolean isStudent() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && "STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"));
  }
}
