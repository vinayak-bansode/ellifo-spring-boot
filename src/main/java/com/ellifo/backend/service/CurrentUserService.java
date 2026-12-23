package com.ellifo.backend.service;

import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CurrentUserService {
  private final UserRepository userRepository;

  public User requireUser(Integer userId) {
    return userRepository
        .findByIdAndOrganization_Id(userId, organizationId())
        .orElseThrow(() -> new IllegalStateException("Authenticated user was not found"));
  }

  public Integer organizationId(Authentication authentication) {
    if (!(authentication instanceof JwtAuthenticationToken jwt)
        || !authentication.isAuthenticated()) {
      throw new AccessDeniedException("Validated JWT authentication is required");
    }
    Object value = jwt.getToken().getClaims().get("organization_id");
    if (value instanceof Number number)
      return number.intValue();
    throw new AccessDeniedException("Authenticated user has no organization");
  }

  public Integer organizationId() {
    return organizationId(SecurityContextHolder.getContext().getAuthentication());
  }

  public Integer userId() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new AccessDeniedException("Validated authentication is required");
    }
    return Integer.valueOf(authentication.getName());
  }

  public String role() {
    if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)) {
      throw new AccessDeniedException("Validated JWT authentication is required");
    }
    return jwt.getToken().getClaimAsString("role");
  }

  public String email() {
    if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)) {
      throw new AccessDeniedException("Validated JWT authentication is required");
    }
    return jwt.getToken().getClaimAsString("email");
  }

  public boolean hasAcademicYearClaimFor(Integer organizationId) {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && authentication.isAuthenticated()
        && organizationId(authentication).equals(organizationId)
        && jwt.getToken().getClaims().containsKey("academic_year_id");
  }

  public Integer academicYearId() {
    if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)) {
      throw new AccessDeniedException("Validated JWT authentication is required");
    }
    Object value = jwt.getToken().getClaims().get("academic_year_id");
    return value instanceof Number number ? number.intValue() : null;
  }

  public List<Integer> accessibleStandardIds() {
    Object value = token().getToken().getClaims().get("accessible_standard_ids");
    if (!(value instanceof Collection<?> rows))
      return List.of();
    return rows.stream().filter(Number.class::isInstance).map(Number.class::cast)
        .map(Number::intValue).distinct().toList();
  }

  public List<Integer> accessibleStudentIds() {
    Object value = token().getToken().getClaims().get("accessible_student_ids");
    if (!(value instanceof Collection<?> rows))
      return List.of();
    return rows.stream().filter(Number.class::isInstance).map(Number.class::cast)
        .map(Number::intValue).distinct().toList();
  }

  public Map<String, List<Integer>> accessibleStudentStandardIds() {
    Object value = token().getToken().getClaims().get("accessible_student_standard_ids");
    if (!(value instanceof Map<?, ?> rows))
      return Map.of();
    Map<String, List<Integer>> result = new LinkedHashMap<>();
    rows.forEach((studentId, rawIds) -> {
      if (rawIds instanceof Collection<?> ids) {
        result.put(String.valueOf(studentId), ids.stream().filter(Number.class::isInstance)
            .map(Number.class::cast).map(Number::intValue).distinct().toList());
      }
    });
    return result;
  }

  private JwtAuthenticationToken token() {
    if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)
        || !jwt.isAuthenticated()) {
      throw new AccessDeniedException("Validated JWT authentication is required");
    }
    return jwt;
  }
}
