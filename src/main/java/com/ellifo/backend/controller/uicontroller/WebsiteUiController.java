package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import com.ellifo.backend.repository.OrganizationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Routes the apex local host to the public website and tenant hosts to their product login. */
@Controller
@RequiredArgsConstructor
public class WebsiteUiController {
  private final TenantHostResolver tenantHostResolver;
  private final OrganizationRepository organizationRepository;

  @Value("${app.product.api-base-url:/api}")
  private String productApiBaseUrl;
  @Value("${app.product.tenant-domain-suffix:localhost}")
  private String tenantDomainSuffix;

  @GetMapping("/")
  public String home(HttpServletRequest request, Authentication authentication, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isEmpty()) return "forward:/index.html";
    if (authentication != null
        && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      return "redirect:/dashboard";
    }
    var tenant = organizationRepository
        .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get());
    if (tenant.isEmpty()) return "forward:/index.html";
    model.addAttribute("tenantOrganizationId", tenant.get().getId());
    model.addAttribute("tenantOrganizationName", tenant.get().getName());
    model.addAttribute("tenantOrganizationLogoUrl", tenant.get().getLogoUrl());
    model.addAttribute("productApiBaseUrl", productApiBaseUrl);
    return "product/auth/login";
  }

  @GetMapping("/login")
  public String login(HttpServletRequest request, Authentication authentication, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isEmpty()) {
      model.addAttribute("productApiBaseUrl", productApiBaseUrl);
      return "product/auth/login";
    }
    var tenant = organizationRepository
        .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get());
    if (tenant.isEmpty()) return "forward:/index.html";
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

  @GetMapping("/register")
  public String register(HttpServletRequest request, Authentication authentication, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isPresent()) {
      return organizationRepository
          .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get())
          .isPresent()
          ? "redirect:/login"
          : "forward:/index.html";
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
