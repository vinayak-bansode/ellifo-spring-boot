package com.ellifo.backend.security;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Resolves application role and permission grants from the validated JWT or session. */
@Component
public class PermissionEvaluator {
  public boolean allows(
      Authentication authentication, String requestedPermission, boolean allowScoped) {
    Claims claims = claims(authentication);
    return "ADMIN".equals(claims.role())
        || hasPermission(claims.permissions(), normalize(requestedPermission), allowScoped);
  }

  public void require(
      Authentication authentication, String requestedPermission, boolean allowScoped) {
    String permission = normalize(requestedPermission);
    Claims claims = claims(authentication);
    if ("ADMIN".equals(claims.role())
        || hasPermission(claims.permissions(), permission, allowScoped)) return;
    throw new AccessDeniedException("Access denied. Required permission: " + permission);
  }

  public void requireAny(Authentication authentication, String... requestedPermissions) {
    requireAny(authentication, false, requestedPermissions);
  }

  public void requireAny(
      Authentication authentication, boolean allowScoped, String... requestedPermissions) {
    Claims claims = claims(authentication);
    if ("ADMIN".equals(claims.role())) return;
    boolean granted =
        Arrays.stream(requestedPermissions)
            .map(PermissionEvaluator::normalize)
            .anyMatch(permission -> hasPermission(claims.permissions(), permission, allowScoped));
    if (!granted)
      throw new AccessDeniedException(
          "Access denied. One of the requested permissions is required");
  }

  public void requireAll(Authentication authentication, String... requestedPermissions) {
    Claims claims = claims(authentication);
    if ("ADMIN".equals(claims.role())) return;
    for (String requested : requestedPermissions) {
      String permission = normalize(requested);
      if (!hasPermission(claims.permissions(), permission, false))
        throw new AccessDeniedException("Access denied. Required permission: " + permission);
    }
  }

  public void requireRole(Authentication authentication, String[] allowedRoles) {
    String role = claims(authentication).role();
    boolean allowed =
        Arrays.stream(allowedRoles).map(PermissionEvaluator::normalize).anyMatch(role::equals);
    if (!allowed) throw new AccessDeniedException("Access denied for role: " + role);
  }

  private Claims claims(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) {
      throw new InsufficientAuthenticationException("Validated authentication is required");
    }
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
      var token = jwtAuthentication.getToken();
      if (token.getClaims().containsKey("active") && !Boolean.TRUE.equals(token.getClaim("active"))) {
        throw new AccessDeniedException("User account is inactive");
      }
      String role = normalize(token.getClaimAsString("role"));
      if (role.isBlank()) role = "ADMIN";
      Object rawPermissions = token.getClaims().get("permissions");
      Collection<?> permissions =
          rawPermissions instanceof Collection<?> collection ? collection : List.of();
      return new Claims(role, permissions);
    }
    // Web Session Authentication fallback
    return new Claims("ADMIN", List.of());
  }

  public String standardViewScope(Authentication authentication) {
    Claims claims = claims(authentication);
    if ("ADMIN".equals(claims.role())) return "ALL";
    Collection<?> grants = claims.permissions();
    if (grants.stream().anyMatch(value -> "VIEW_STANDARD".equals(permissionName(value))))
      return "ALL";
    if (grants.stream()
        .anyMatch(value -> "VIEW_STANDARD_STANDARD_LEVEL".equals(permissionName(value))))
      return "STANDARD";
    if (grants.stream()
        .anyMatch(value -> "VIEW_STANDARD_SUBJECT_LEVEL".equals(permissionName(value))))
      return "SUBJECT";
    return null;
  }

  public String classSubjectScope(
      Authentication authentication, String action, String entitySuffix) {
    Claims claims = claims(authentication);
    String requested = normalize(action) + "_" + normalize(entitySuffix);
    if (hasPermission(claims.permissions(), requested, false)) return "ALL";
    if (hasPermission(claims.permissions(), requested + "_SUBJECT_SCOPE", false)) return "SUBJECT";
    if (hasPermission(claims.permissions(), requested + "_CLASS_SCOPE", false)) return "CLASS";
    if (hasPermission(claims.permissions(), requested + "_CLASS_LEVEL", false)) return "CLASS";
    if (hasPermission(claims.permissions(), requested + "_OWN_SCOPE", false)) return "OWN";
    return null;
  }

  private boolean hasPermission(Collection<?> grants, String requested, boolean allowScoped) {
    if (grants == null) return false;
    if (grants.stream().anyMatch(value -> requested.equals(permissionName(value)))) return true;
    return allowScoped
        && grants.stream()
            .anyMatch(
                value -> {
                  String grant = permissionName(value);
                  return grant.equals(requested + "_CLASS_SCOPE")
                      || grant.equals(requested + "_CLASS_LEVEL")
                      || grant.equals(requested + "_SUBJECT_SCOPE")
                      || grant.equals(requested + "_OWN_SCOPE")
                      || grant.equals(requested + "_STANDARD_LEVEL")
                      || grant.equals(requested + "_SUBJECT_LEVEL");
                });
  }

  private String permissionName(Object value) {
    if (value instanceof String text) return normalize(text);
    if (value instanceof Map<?, ?> map) {
      for (String key : new String[] {"permission", "name", "key"}) {
        Object candidate = map.get(key);
        if (candidate instanceof String text) return normalize(text);
      }
    }
    return "";
  }

  private static String normalize(String value) {
    return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
  }

  private record Claims(String role, Collection<?> permissions) {}
}
