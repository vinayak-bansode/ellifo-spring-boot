package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import com.ellifo.backend.repository.OrganizationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.stereotype.Component;

/** Routes the apex local host to the public website and tenant hosts to their product login. */
@Component
@RequiredArgsConstructor
public class WebsiteUiController {
  private final TenantHostResolver tenantHostResolver;
  private final OrganizationRepository organizationRepository;

  @Value("${app.product.api-base-url:/api}")
  private String productApiBaseUrl;
  @Value("${app.product.tenant-domain-suffix:localhost}")
  private String tenantDomainSuffix;
  @Value("${app.product.platform-host-label:app}")
  private String platformHostLabel;
  @Value("${app.public-base-url:https://ellifo.com}")
  private String publicWebsiteBaseUrl = "https://ellifo.com";

  public String home(HttpServletRequest request, Authentication authentication, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isEmpty()) return publicWebsiteRedirect(request);
    if (authentication != null
        && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      return "redirect:/dashboard";
    }
    var tenant = organizationRepository
        .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get());
    if (tenant.isEmpty()) {
      if (platformHostLabel.equalsIgnoreCase(tenantSlug.get())) return platformLogin(model);
      return publicWebsiteRedirect(request);
    }
    model.addAttribute("tenantOrganizationId", tenant.get().getId());
    model.addAttribute("tenantOrganizationName", tenant.get().getName());
    model.addAttribute("tenantOrganizationLogoUrl", tenant.get().getLogoUrl());
    model.addAttribute("productApiBaseUrl", productApiBaseUrl);
    return "product/auth/login";
  }

  public String login(HttpServletRequest request, Authentication authentication, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isEmpty()) return platformLogin(model);
    var tenant = organizationRepository
        .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get());
    if (tenant.isEmpty()) {
      if (platformHostLabel.equalsIgnoreCase(tenantSlug.get())) return platformLogin(model);
      return publicWebsiteRedirect(request);
    }
    if (authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      return "redirect:/dashboard";
    }
    model.addAttribute("tenantOrganizationId", tenant.get().getId());
    model.addAttribute("tenantOrganizationName", tenant.get().getName());
    model.addAttribute("tenantOrganizationLogoUrl", tenant.get().getLogoUrl());
    model.addAttribute("productApiBaseUrl", productApiBaseUrl);
    return "product/auth/login";
  }

  private String platformLogin(Model model) {
    var schools = new java.util.ArrayList<com.ellifo.backend.dto.SchoolLoginOptionDto>();
    for (var school : organizationRepository.findAll(org.springframework.data.domain.Sort.by("name").ascending())) {
      if (school.isActive() && school.getDeletedAt() == null)
        schools.add(new com.ellifo.backend.dto.SchoolLoginOptionDto(school.getId(), school.getName(), school.getSlug()));
    }
    model.addAttribute("loginSchools", schools);
    model.addAttribute("tenantDomainSuffix", tenantHostResolver.tenantDomainSuffix());
    model.addAttribute("productApiBaseUrl", productApiBaseUrl);
    return "product/auth/login";
  }

  public String publicWebsiteRedirect(HttpServletRequest request) {
    String baseUrl = publicWebsiteBaseUrl.replaceAll("/+$", "");
    String query = request.getQueryString();
    return "redirect:" + baseUrl + request.getRequestURI() + (query == null ? "" : "?" + query);
  }

  public String register(HttpServletRequest request, Authentication authentication, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isPresent() && !platformHostLabel.equalsIgnoreCase(tenantSlug.get())) {
      return organizationRepository
          .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get())
          .isPresent()
          ? "redirect:/login"
          : publicWebsiteRedirect(request);
    }
    if (authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      return "redirect:/dashboard";
    }
    model.addAttribute("productApiBaseUrl", productApiBaseUrl);
    model.addAttribute("tenantDomainSuffix", tenantDomainSuffix);
    return "product/auth/register";
  }
}
