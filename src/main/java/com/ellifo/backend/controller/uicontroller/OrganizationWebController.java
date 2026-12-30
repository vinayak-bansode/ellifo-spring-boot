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
 * Controller handling Organization profile, Academic Year management, Migration, and Settings UI entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class OrganizationWebController {

  @GetMapping(value = { "/organization", "/organization/organization-page" }, produces = MediaType.TEXT_HTML_VALUE)
  public String organizationPage(HttpServletRequest request, Model model) {
    populateOrgModel("Organization", "View and manage your school profile and organization details.", "/organizations", "organization", request, model);
    return "product/organization-organization-page/organization-organization-page";
  }

  @GetMapping(value = "/organization/academic-year", produces = MediaType.TEXT_HTML_VALUE)
  public String academicYear(HttpServletRequest request, Model model) {
    populateOrgModel("Academic years", "Manage school years and their student transitions.", "/academic-years", "academic-years", request, model);
    return "product/organization-academic-year/organization-academic-year";
  }

  @GetMapping(value = "/organization/migration", produces = MediaType.TEXT_HTML_VALUE)
  public String academicMigration(HttpServletRequest request, Model model) {
    populateOrgModel("Academic migration", "Review migration history and move students between academic years.", "/migration/history", "migration", request, model);
    return "product/organization-migration/organization-migration";
  }

  @GetMapping(value = "/organization/configs", produces = MediaType.TEXT_HTML_VALUE)
  public String organizationConfigs(HttpServletRequest request, Model model) {
    populateOrgModel("Organization settings", "Configure school integrations and organization preferences.", "/configs", "settings", request, model);
    return "product/organization-configs/organization-configs";
  }

  @GetMapping(value = { "/configs", "/academic-years", "/migration" }, produces = MediaType.TEXT_HTML_VALUE)
  public String administrationAlias(HttpServletRequest request) {
    return "redirect:" + switch (request.getServletPath()) {
      case "/academic-years" -> "/organization/academic-year";
      case "/migration" -> "/organization/migration";
      default -> "/organization/configs";
    };
  }

  @GetMapping(value = "/settings", produces = MediaType.TEXT_HTML_VALUE)
  public String settings(HttpServletRequest request, Model model) {
    populateOrgModel("Settings", "Manage school preferences and account settings.", "/configs", "settings", request, model);
    return "product/settings/settings";
  }

  @GetMapping(value = "/profile", produces = MediaType.TEXT_HTML_VALUE)
  public String profile(HttpServletRequest request, Model model) {
    populateOrgModel("My profile", "View and update your school account details.", "/users/me", "profile", request, model);
    return "product/profile/profile";
  }

  private void populateOrgModel(String title, String subtitle, String endpoint, String activeNav, HttpServletRequest request, Model model) {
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
