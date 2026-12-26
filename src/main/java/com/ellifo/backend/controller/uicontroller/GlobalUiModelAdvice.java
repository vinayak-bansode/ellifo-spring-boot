package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
@RequiredArgsConstructor
public class GlobalUiModelAdvice {
  private final CurrentUserService currentUserService;
  private final OrganizationRepository organizationRepository;
  private final AcademicYearRepository academicYearRepository;

  @ModelAttribute
  public void addGlobalUiAttributes(Model model, Authentication authentication) {
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication && authentication.isAuthenticated()) {
      Jwt jwt = jwtAuthentication.getToken();
      Integer organizationId = currentUserService.organizationId();
      Integer academicYearId = currentUserService.academicYearId();

      model.addAttribute("displayName", firstNonBlank(
          jwt.getClaimAsString("name"), jwt.getClaimAsString("first_name"),
          jwt.getClaimAsString("email"), "School administrator"));
      model.addAttribute("roleLabel", firstNonBlank(jwt.getClaimAsString("role"), "User").replace('_', ' '));
      model.addAttribute("profileEmail", firstNonBlank(jwt.getClaimAsString("email"), "Account email"));
      model.addAttribute("organizationName", organizationId == null ? "Your school"
          : organizationRepository.findById(organizationId)
              .map(Organization::getName).orElse("Your school"));
      model.addAttribute("academicYear", (academicYearId == null || organizationId == null) ? "Academic year"
          : academicYearRepository.findByIdAndOrganization_Id(academicYearId, organizationId)
              .map(AcademicYear::getName).orElse("Academic year"));
    }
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
