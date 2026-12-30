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
 * Controller handling Assessments and Exams UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class ExamWebController {

  @GetMapping(value = "/exams", produces = MediaType.TEXT_HTML_VALUE)
  public String exams(HttpServletRequest request, Model model) {
    populateExamModel("Assessments and exams", "Manage exam schedules, marks, and published results.", "/exams/list", request, model);
    return "product/exams/exams";
  }

  @GetMapping(value = "/exams/{id}/results", produces = MediaType.TEXT_HTML_VALUE)
  public String examResults(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Exam result entry");
    model.addAttribute("pageSubtitle", "Enter and review marks for each student.");
    model.addAttribute("activeNav", "exams");
    model.addAttribute("examId", id);
    return "product/exams/exam-results";
  }

  private void populateExamModel(String title, String subtitle, String endpoint, HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", "exams");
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
