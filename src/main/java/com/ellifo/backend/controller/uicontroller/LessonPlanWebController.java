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
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Controller handling Lesson Plans UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class LessonPlanWebController {

  @GetMapping(value = "/lesson-plans", produces = MediaType.TEXT_HTML_VALUE)
  public String lessonPlans(HttpServletRequest request, Model model) {
    populateLessonPlanModel("Lesson plans", "Plan teaching, track syllabus coverage, and review lesson resources.", "/lesson-plans/list", request, model);
    return "product/lesson-plans/lesson-plans";
  }

  @GetMapping(value = "/lesson-plans/form", produces = MediaType.TEXT_HTML_VALUE)
  public String lessonPlanForm(
      @RequestParam(required = false) Integer id,
      @RequestParam(defaultValue = "false") boolean embedded,
      Model model) {
    model.addAttribute("pageTitle", id == null ? "Create lesson plan" : "Edit lesson plan");
    model.addAttribute("pageSubtitle", "Plan a lesson, add teaching content, and connect it to your timetable.");
    model.addAttribute("activeNav", "lesson-plans");
    model.addAttribute("lessonPlanId", id);
    model.addAttribute("embedded", embedded);
    return "product/lesson-plans/lesson-plan-form";
  }

  private void populateLessonPlanModel(String title, String subtitle, String endpoint, HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", "lesson-plans");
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
