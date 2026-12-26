package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

/** User-facing product routes without the internal /product URL prefix. */
@Controller
@RequiredArgsConstructor
public class ProductRouteController {
  private final JwtDecoder jwtDecoder;
  private final SecurityContextRepository productSecurityContextRepository;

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
    HttpSession session = request.getSession(true);
    session.setAttribute(
        org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        context);
    productSecurityContextRepository.saveContext(context, request, response);
    if (sessionRequest.rememberMe()) {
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
    if (session != null)
      session.invalidate();
    productSecurityContextRepository.saveContext(
        SecurityContextHolder.createEmptyContext(), request, response);
    return "redirect:/login";
  }
}
