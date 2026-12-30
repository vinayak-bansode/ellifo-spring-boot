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
 * Controller handling User management, Team staff, and Access Control UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class UserWebController {

  @GetMapping(value = "/team", produces = MediaType.TEXT_HTML_VALUE)
  public String team(HttpServletRequest request, Model model) {
    populateUserModel("Team", "Manage staff accounts and school roles.", "/users", "team", request, model);
    return "product/team/team";
  }

  @GetMapping(value = "/access-control", produces = MediaType.TEXT_HTML_VALUE)
  public String accessControl(HttpServletRequest request, Model model) {
    populateUserModel("Access control", "Review roles and the permissions available across Ellifo.", "/users/permissions/structure", "access-control", request, model);
    return "product/access-control/access-control";
  }

  private void populateUserModel(String title, String subtitle, String endpoint, String activeNav, HttpServletRequest request, Model model) {
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", activeNav);
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("isStudent", isStudent());
    model.addAttribute("moduleNav", List.of());
  }

  private boolean isStudent() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && "STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"));
  }
}
