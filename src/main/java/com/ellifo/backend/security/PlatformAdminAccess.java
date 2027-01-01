package com.ellifo.backend.security;

import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** The APS tenant and named, authenticated accounts jointly authorize platform administration. */
@Service
@Transactional(readOnly = true)
public class PlatformAdminAccess {
  public static final String SCHOOL_SLUG = "aps";
  private static final Set<String> EMAILS = Set.of(
      "vinayakbansode5@gmail.com", "area.xperties@gmail.com");
  private final UserRepository users;
  private final OrganizationRepository organizations;
  private final String host;
  private final boolean local;

  public PlatformAdminAccess(UserRepository users, OrganizationRepository organizations,
      @Value("${app.product.tenant-domain-suffix:localhost}") String suffix) {
    this.users = users;
    this.organizations = organizations;
    String domain = suffix.toLowerCase(Locale.ROOT).replaceAll("^\\.+|\\.+$", "");
    this.host = SCHOOL_SLUG + "." + domain;
    this.local = "localhost".equals(domain);
  }

  public boolean allowed(Authentication authentication, HttpServletRequest request) {
    if (!(authentication instanceof JwtAuthenticationToken jwt) || !authentication.isAuthenticated()
        || !host.equalsIgnoreCase(request.getServerName())) return false;
    String rawHost = request.getHeader("Host");
    if (rawHost != null && !rawHost.equalsIgnoreCase(host)
        && !rawHost.toLowerCase(Locale.ROOT).matches(java.util.regex.Pattern.quote(host) + ":[0-9]{1,5}")) return false;
    if (!trustedOrigin(request.getHeader("Origin"))) return false;
    var token = jwt.getToken();
    String email = normalize(token.getClaimAsString("email"));
    if (!EMAILS.contains(email) || token.getExpiresAt() == null
        || !token.getExpiresAt().isAfter(Instant.now())
        || Boolean.FALSE.equals(token.getClaim("active"))
        || Boolean.TRUE.equals(token.getClaim("must_change_password"))) return false;
    Integer id;
    try { id = Integer.valueOf(token.getSubject()); }
    catch (NumberFormatException exception) { return false; }
    var user = users.findById(id).orElse(null);
    if (user == null || !user.isActive() || user.isMustChangePassword()
        || !email.equals(normalize(user.getEmail())) || user.getOrganization() == null) return false;
    Integer organizationId = user.getOrganization().getId();
    Object claimedOrganization = token.getClaims().get("organization_id");
    if (organizationId == null || !organizationId.toString().equals(String.valueOf(claimedOrganization))) return false;
    var organization = organizations.findById(organizationId).orElse(null);
    return organization != null && organization.isActive() && organization.getDeletedAt() == null
        && SCHOOL_SLUG.equalsIgnoreCase(organization.getSlug());
  }

  public void require(Authentication authentication) {
    if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)
        || !allowed(authentication, attributes.getRequest())) {
      throw new AccessDeniedException("This panel is restricted to the APS platform administrators.");
    }
  }

  private boolean trustedOrigin(String origin) {
    if (origin == null || origin.isBlank()) return true;
    try {
      URI uri = URI.create(origin);
      return host.equalsIgnoreCase(uri.getHost()) && (local
          ? Set.of("http", "https").contains(uri.getScheme())
          : "https".equals(uri.getScheme()) && (uri.getPort() == -1 || uri.getPort() == 443));
    } catch (IllegalArgumentException exception) { return false; }
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
  }
}
