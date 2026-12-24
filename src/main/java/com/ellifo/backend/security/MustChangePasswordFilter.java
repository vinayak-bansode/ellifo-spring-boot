package com.ellifo.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class MustChangePasswordFilter extends OncePerRequestFilter {
  private final ObjectMapper objectMapper;

  public MustChangePasswordFilter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt
        && Boolean.TRUE.equals(jwt.getToken().getClaim("must_change_password"))
        && !allowedBeforePasswordChange(request.getServletPath())) {
      response.setStatus(HttpServletResponse.SC_FORBIDDEN);
      response.setContentType("application/json");
      objectMapper.writeValue(
          response.getOutputStream(),
          Map.of(
              "success", false,
              "code", "PASSWORD_CHANGE_REQUIRED",
              "message", "Please set a new password to continue"));
      return;
    }
    filterChain.doFilter(request, response);
  }

  private boolean allowedBeforePasswordChange(String path) {
    return "/auth/change-password".equals(path) || "/users/fcm-token".equals(path);
  }
}
