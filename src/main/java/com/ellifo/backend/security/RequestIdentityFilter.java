package com.ellifo.backend.security;

import com.ellifo.backend.config.RequestLoggingFilter;
import com.ellifo.backend.repository.OrganizationRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/** Runs after authentication for both bearer tokens and browser sessions. */
@Slf4j
@RequiredArgsConstructor
public class RequestIdentityFilter extends OncePerRequestFilter {
  private final OrganizationRepository organizations;

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain chain) throws ServletException, IOException {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)) {
      MDC.put("userId", RequestLoggingFilter.safe(authentication.getName()));
      MDC.put("user", RequestLoggingFilter.safe(authentication.getName()));
      if (authentication instanceof JwtAuthenticationToken jwt) {
        String email = jwt.getToken().getClaimAsString("email");
        if (email != null) MDC.put("user", RequestLoggingFilter.safe(email));
        Object organizationId = jwt.getToken().getClaims().get("organization_id");
        if (organizationId != null) {
          MDC.put("schoolId", RequestLoggingFilter.safe(organizationId.toString()));
          try {
            organizations.findNameById(Integer.valueOf(organizationId.toString()))
                .ifPresent(name -> MDC.put("school", RequestLoggingFilter.safe(name)));
          } catch (RuntimeException exception) {
            // Observability must not prevent the actual request from being handled.
            log.debug("Could not resolve school name for request logging", exception);
          }
        }
      }
    }
    chain.doFilter(request, response);
  }
}
