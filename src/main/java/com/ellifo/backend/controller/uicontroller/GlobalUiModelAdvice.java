package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.service.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
@RequiredArgsConstructor
public class GlobalUiModelAdvice {
  private final CurrentUserService currentUserService;
  private final com.ellifo.backend.security.PlatformAdminAccess platformAdminAccess;
  private final OrganizationRepository organizationRepository;
  private final AcademicYearRepository academicYearRepository;
  private final com.ellifo.backend.security.PermissionEvaluator permissionEvaluator;

  @Value("${app.google.client-id:}")
  private String googleClientId;

  @Value("${app.google.redirect-uri:}")
  private String googleRedirectUri;

  @ModelAttribute
  public void addGlobalUiAttributes(
      Model model, Authentication authentication, HttpServletRequest request) {
    model.addAttribute("currentPath", request.getRequestURI());
    boolean platformAdminAllowed = platformAdminAccess.allowed(authentication, request);
    model.addAttribute("platformAdminAllowed", platformAdminAllowed);
    if (platformAdminAllowed && authentication instanceof JwtAuthenticationToken jwt)
      model.addAttribute("platformAdminEmail", jwt.getToken().getClaimAsString("email"));
    model.addAttribute("googleClientId", googleClientId);
    model.addAttribute("googleRedirectUri", googleRedirectUri);
    model.addAttribute("uiAccess", new com.ellifo.backend.security.ProductUiAccess(permissionEvaluator, authentication));
    addBreadcrumb(model, request.getRequestURI());
    if (request.getRequestURI().startsWith("/transport/") && authentication != null && authentication.isAuthenticated()) {
      model.addAttribute("transportCanAdd", permissionEvaluator.allows(authentication, "ADD_TRANSPORT", false));
      model.addAttribute("transportCanEdit", permissionEvaluator.allows(authentication, "EDIT_TRANSPORT", false));
      model.addAttribute("transportCanDelete", permissionEvaluator.allows(authentication, "DELETE_TRANSPORT", false));
    }
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication && authentication.isAuthenticated()) {
      Jwt jwt = jwtAuthentication.getToken();
      Integer organizationId = currentUserService.organizationId();
      Integer academicYearId = currentUserService.academicYearId();

      model.addAttribute("displayName", firstNonBlank(
          jwt.getClaimAsString("name"), jwt.getClaimAsString("first_name"),
          jwt.getClaimAsString("email"), "School administrator"));
      model.addAttribute("roleLabel", firstNonBlank(jwt.getClaimAsString("role"), "User").replace('_', ' '));
      model.addAttribute("profileEmail", firstNonBlank(jwt.getClaimAsString("email"), "Account email"));
      Organization organization = organizationId == null ? null
          : organizationRepository.findById(organizationId).orElse(null);
      model.addAttribute("organizationName", organization == null ? "Your school"
          : firstNonBlank(organization.getName(), "Your school"));
      model.addAttribute("organizationLogoUrl", organization == null ? null
          : firstNonBlank(organization.getLogoUrl(), null));
      model.addAttribute("academicYear", (academicYearId == null || organizationId == null) ? "Academic year"
          : academicYearRepository.findByIdAndOrganization_Id(academicYearId, organizationId)
              .map(AcademicYear::getName).orElse("Academic year"));
    }
  }

  private void addBreadcrumb(Model model, String path) {
    String parent = null;
    String parentUrl = null;
    String current = null;
    if (path.matches("^/students/(new|form|detail(?:/\\d+)?|\\d+/view)$")) {
      parent = "Students";
      parentUrl = "/students";
      current = firstNonBlank(modelString(model, "breadcrumbCurrent"),
          modelString(model, "pageTitle"), null, "Student details");
    } else if (path.matches("^/(admissions|enquiries)/(form|form-configuration)$")) {
      parent = "admissions".equals(path.split("/")[1]) ? "Admissions" : "Enquiries";
      parentUrl = "/" + path.split("/")[1];
    } else if (path.matches("^/exams/\\d+/results$")) {
      parent = "Exams";
      parentUrl = "/exams";
    } else if (path.matches("^/skills/\\d+/results$")) {
      parent = "Skills";
      parentUrl = "/skills";
    } else if (path.matches("^/events/(new|\\d+(/edit)?)$")) {
      parent = "Events & Announcements";
      parentUrl = "/events";
    } else if (path.equals("/lesson-plans/form")) {
      parent = "Lesson plans";
      parentUrl = "/lesson-plans";
    } else if (path.matches("^/homework/detail/\\d+$")) {
      parent = "Homework";
      parentUrl = "/homework";
    } else if (path.equals("/academic-planner/detail") || path.equals("/academic-planner/form")) {
      parent = "Events & Announcements";
      parentUrl = "/events";
    } else if (path.matches("^/transport/routes/(form|detail)$")) {
      parent = "Transport routes";
      parentUrl = "/transport/routes";
    } else if (path.equals("/transport/trips/detail")) {
      parent = "Transport trips";
      parentUrl = "/transport/trips";
    }
    if (parent == null) return;
    if (current == null) current = firstNonBlank(modelString(model, "pageTitle"), "Details");
    model.addAttribute("breadcrumbParent", parent);
    model.addAttribute("breadcrumbParentUrl", parentUrl);
    model.addAttribute("breadcrumbCurrent", current);
  }

  private String modelString(Model model, String key) {
    Object value = model.asMap().get(key);
    return value == null ? null : value.toString();
  }

  private static String firstNonBlank(String first, String fallback) {
    return first != null && !first.isBlank() ? first : fallback;
  }

  private static String firstNonBlank(String first, String second, String third, String fallback) {
    for (String value : new String[] { first, second, third }) {
      if (value != null && !value.isBlank()) return value;
    }
    return fallback;
  }
}
