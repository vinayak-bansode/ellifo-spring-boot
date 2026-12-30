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
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Controller handling Homework and Study Materials UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class HomeworkWebController {

  @GetMapping(value = "/homework", produces = MediaType.TEXT_HTML_VALUE)
  public String homework(HttpServletRequest request, Model model) {
    populateHomeworkModel("Homework", "Create assignments, track due dates, and review student work.", "/homework/class", "homework", request, model);
    return "product/homework/homework";
  }

  @GetMapping(value = "/study-materials", produces = MediaType.TEXT_HTML_VALUE)
  public String studyMaterials(HttpServletRequest request, Model model) {
    populateHomeworkModel("Study materials", "Share class resources and learning files with students.", "/study-materials/list", "study-materials", request, model);
    return "product/study-materials/study-materials";
  }

  @GetMapping(value = "/homework/detail/{id}", produces = MediaType.TEXT_HTML_VALUE)
  public String homeworkDetail(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Homework submissions");
    model.addAttribute("pageSubtitle", "Review each student’s submission and grading status.");
    model.addAttribute("activeNav", "homework");
    model.addAttribute("homeworkId", id);
    return "product/homework/homework-detail";
  }

  private void populateHomeworkModel(String title, String subtitle, String endpoint, String activeNav, HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", activeNav);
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
