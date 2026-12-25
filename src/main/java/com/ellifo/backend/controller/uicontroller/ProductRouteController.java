package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

/** User-facing product routes without the internal /product URL prefix. */
@Controller
@RequiredArgsConstructor
public class ProductRouteController {
  private final JwtDecoder jwtDecoder;
  private final SecurityContextRepository productSecurityContextRepository;

  @GetMapping(value = "/dashboard", produces = MediaType.TEXT_HTML_VALUE)
  public String dashboard(Authentication authentication, Model model) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
      return "redirect:/login";
    }
    Jwt jwt = jwtAuthentication.getToken();
    model.addAttribute("productUser", jwt.getClaims());
    model.addAttribute("displayName", firstNonBlank(
        jwt.getClaimAsString("name"), jwt.getClaimAsString("first_name"),
        jwt.getClaimAsString("email"), "School administrator"));
    model.addAttribute("roleLabel", firstNonBlank(jwt.getClaimAsString("role"), "User").replace('_', ' '));
    model.addAttribute("organizationName", firstNonBlank(jwt.getClaimAsString("organization_name"), "Your school"));
    model.addAttribute("academicYear", firstNonBlank(jwt.getClaimAsString("academic_year"), "Academic year"));
    return "product/dashboard";
  }

  @PostMapping(value = "/session", consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ProductUiController.SessionResponse createSession(
      @Valid @RequestBody ProductUiController.SessionRequest sessionRequest,
      HttpServletRequest request,
      HttpServletResponse response) {
    Jwt jwt = jwtDecoder.decode(sessionRequest.token());
    Authentication authentication = new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    request.changeSessionId();
    request.getSession(true).setAttribute(
        org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        context);
    productSecurityContextRepository.saveContext(context, request, response);
    if (sessionRequest.rememberMe()) {
      HttpSession session = request.getSession(false);
      session.setMaxInactiveInterval(60 * 60 * 24 * 30);
      response.addHeader("Set-Cookie", ResponseCookie.from("JSESSIONID", session.getId())
          .httpOnly(true).secure(request.isSecure()).sameSite("Lax").path("/")
          .maxAge(Duration.ofDays(30)).build().toString());
    }
    return new ProductUiController.SessionResponse(true, "/dashboard");
  }

  @PostMapping("/logout")
  public String logout(HttpServletRequest request, HttpServletResponse response) {
    SecurityContextHolder.clearContext();
    HttpSession session = request.getSession(false);
    if (session != null) session.invalidate();
    productSecurityContextRepository.saveContext(
        SecurityContextHolder.createEmptyContext(), request, response);
    return "redirect:/login";
  }

  private static String firstNonBlank(String first, String second) {
    return first != null && !first.isBlank() ? first : second;
  }

  private static String firstNonBlank(String first, String second, String third, String fallback) {
    for (String value : new String[] {first, second, third}) {
      if (value != null && !value.isBlank()) return value;
    }
    return fallback;
  }
}
