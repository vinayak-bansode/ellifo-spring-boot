package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.ellifo.backend.repository.OrganizationRepository;

/**
 * MVC entry points for the server-rendered product shell. JSON API controllers
 * remain separate.
 */
@Controller
@RequestMapping("/product")
@RequiredArgsConstructor
public class ProductUiController {
  @Value("${app.product.api-base-url:}")
  private String configuredApiBaseUrl;
  private final JwtDecoder jwtDecoder;
  private final SecurityContextRepository productSecurityContextRepository;
  private final TenantHostResolver tenantHostResolver;
  private final OrganizationRepository organizationRepository;

  @GetMapping({ "", "/" })
  public String productHome(Authentication authentication) {
    return authentication == null ? "redirect:/login" : "redirect:/dashboard";
  }

  @GetMapping("/login")
  public String loginPage(Authentication authentication, HttpServletRequest request, Model model) {
    var tenantSlug = tenantHostResolver.tenantSlug(request.getServerName());
    if (tenantSlug.isPresent()) {
      var tenant = organizationRepository
          .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull(tenantSlug.get());
      if (tenant.isEmpty())
        return "product/tenant-not-found";
      model.addAttribute("tenantOrganizationId", tenant.get().getId());
      model.addAttribute("tenantOrganizationName", tenant.get().getName());
    }
    if (authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      return "redirect:/dashboard";
    }
    model.addAttribute("productApiBaseUrl", apiBaseUrl(request));
    return "product/auth/login";
  }

  @GetMapping("/register")
  public String registerPage(Authentication authentication, HttpServletRequest request, Model model) {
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
    model.addAttribute("productApiBaseUrl", apiBaseUrl(request));
    model.addAttribute("tenantDomainSuffix", tenantDomainSuffix());
    return "product/auth/register";
  }

  @GetMapping("/dashboard")
  public String dashboard(Authentication authentication, Model model) {
    return "redirect:/dashboard";
  }

  /**
   * Converts a token returned by the existing auth API into a server-side web
   * session.
   */
  @PostMapping(value = "/session", consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public SessionResponse createSession(
      @Valid @RequestBody SessionRequest sessionRequest,
      HttpServletRequest request,
      HttpServletResponse response) {
    establishSession(sessionRequest.token(), request, response);
    if (sessionRequest.rememberMe()) {
      request.getSession(false).setMaxInactiveInterval(60 * 60 * 24 * 30);
      response.addHeader("Set-Cookie", ResponseCookie.from("JSESSIONID", request.getSession(false).getId())
          .httpOnly(true).secure(request.isSecure()).sameSite("Lax").path("/")
          .maxAge(java.time.Duration.ofDays(30)).build().toString());
    }
    return new SessionResponse(true, "/dashboard");
  }

  @PostMapping("/logout")
  public String logout(HttpServletRequest request, HttpServletResponse response) {
    SecurityContextHolder.clearContext();
    HttpSession session = request.getSession(false);
    if (session != null)
      session.invalidate();
    productSecurityContextRepository.saveContext(
        SecurityContextHolder.createEmptyContext(), request, response);
    return "redirect:/login";
  }

  private void establishSession(
      String accessToken, HttpServletRequest request, HttpServletResponse response) {
    Jwt jwt = jwtDecoder.decode(accessToken);
    Authentication authentication = new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    HttpSession session = request.getSession(true);
    session.setAttribute(
        org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        context);
    productSecurityContextRepository.saveContext(context, request, response);
  }

  private String apiBaseUrl(HttpServletRequest request) {
    if (configuredApiBaseUrl == null || configuredApiBaseUrl.isBlank() || !configuredApiBaseUrl.startsWith("http")) {
      return request.getContextPath() + "/api";
    }
    return configuredApiBaseUrl.replaceAll("/$", "");
  }

  private String tenantDomainSuffix() {
    return tenantHostResolver.tenantDomainSuffix();
  }

  public record SessionRequest(
      @NotBlank String token,
      @com.fasterxml.jackson.annotation.JsonProperty("remember_me") boolean rememberMe) {
  }

  public record SessionResponse(boolean success, String redirect) {
  }
}
