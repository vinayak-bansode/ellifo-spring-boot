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
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new AccessDeniedException("Validated authentication is required");
    }
    if (authentication instanceof JwtAuthenticationToken jwt) {
      Object value = jwt.getToken().getClaims().get("organization_id");
      if (value instanceof Number number) return number.intValue();
      if (value instanceof String text) {
        try { return Integer.valueOf(text); } catch (NumberFormatException ignored) {}
      }
    }
    try {
      Integer userId = Integer.valueOf(authentication.getName());
      return userRepository.findById(userId)
          .map(u -> u.getOrganization() == null ? null : u.getOrganization().getId())
          .orElseThrow(() -> new AccessDeniedException("Authenticated user has no organization"));
    } catch (Exception e) {
      throw new AccessDeniedException("Authenticated user has no organization");
    }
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
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt) {
      return jwt.getToken().getClaimAsString("role");
    }
    return "ADMIN";
  }

  public String email() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt) {
      return jwt.getToken().getClaimAsString("email");
    }
    return "";
  }

  public boolean hasAcademicYearClaimFor(Integer organizationId) {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && authentication.isAuthenticated()
        && organizationId(authentication).equals(organizationId)
        && jwt.getToken().getClaims().containsKey("academic_year_id");
  }

  public Integer academicYearId() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt) {
      Object value = jwt.getToken().getClaims().get("academic_year_id");
      if (value instanceof Number number) return number.intValue();
    }
    return null;
  }

  public List<Integer> accessibleStandardIds() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt) {
      Object value = jwt.getToken().getClaims().get("accessible_standard_ids");
      if (value instanceof Collection<?> rows) {
        List<Integer> result = new ArrayList<>();
        for (Object r : rows) {
          if (r instanceof Number n) result.add(n.intValue());
        }
        return result;
      }
    }
    return List.of();
  }

  public Map<String, Object> accessibleStudentStandardIds() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt) {
      Object value = jwt.getToken().getClaims().get("accessible_student_standard_ids");
      if (value instanceof Map<?, ?> map) {
        @SuppressWarnings("unchecked")
        Map<String, Object> casted = (Map<String, Object>) map;
        return casted;
      }
    }
    return Map.of();
  }

  public List<Integer> accessibleStudentIds() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwt) {
      Object value = jwt.getToken().getClaims().get("accessible_student_ids");
      if (value instanceof Collection<?> rows) {
        List<Integer> result = new ArrayList<>();
        for (Object r : rows) {
          if (r instanceof Number n) result.add(n.intValue());
        }
        return result;
      }
    }
    return List.of();
  }
}
