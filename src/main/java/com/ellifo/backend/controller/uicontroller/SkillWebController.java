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
 * Controller handling Student Skills assessment UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class SkillWebController {

  @GetMapping(value = "/skills", produces = MediaType.TEXT_HTML_VALUE)
  public String skills(HttpServletRequest request, Model model) {
    populateSkillModel("Skills", "Manage student skills and review assessment results.", "/skills/list", request, model);
    return "product/skills/skills";
  }

  @GetMapping(value = "/skills/{id}/results", produces = MediaType.TEXT_HTML_VALUE)
  public String skillResults(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Skill results");
    model.addAttribute("pageSubtitle", "Enter and review results for each student.");
    model.addAttribute("activeNav", "skills");
    model.addAttribute("skillId", id);
    return "product/skills/skill-results";
  }

  private void populateSkillModel(String title, String subtitle, String endpoint, HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", "skills");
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
