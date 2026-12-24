package com.ellifo.backend.service;

import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.entity.User;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class JwtService {
  private final JwtEncoder encoder;
  private final String issuer;
  private final String audience;
  private final long webExpirySeconds;
  private final long mobileExpirySeconds;

  public JwtService(
      JwtEncoder encoder,
      @Value("${app.jwt.issuer}") String issuer,
      @Value("${app.jwt.audience}") String audience,
      @Value("${app.jwt.web-expiry-seconds:14400}") long webExpirySeconds,
      @Value("${app.jwt.mobile-expiry-seconds:31536000}") long mobileExpirySeconds) {
    this.encoder = encoder;
    this.issuer = issuer;
    this.audience = audience;
    this.webExpirySeconds = webExpirySeconds;
    this.mobileExpirySeconds = mobileExpirySeconds;
  }

  public LoginResponse issue(User user, AccessibleDataService.StandardScope scope) {
    Instant now = Instant.now();
    JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
        .issuer(issuer)
        .audience(List.of(audience))
        .subject(user.getId().toString())
        .claim("role", user.getRole())
        .claim("email", user.getEmail())
        .claim("user_type", user.getUserType())
        .claim("must_change_password", user.isMustChangePassword())
        .claim("permissions", user.getPermissions() == null ? List.of() : user.getPermissions())
        .claim("active", user.isActive())
        .claim("accessible_standard_ids", scope.standardIds())
        .claim("accessible_student_ids", scope.studentIds())
        .claim("accessible_student_standard_ids", scope.studentStandardIds())
        .issuedAt(now)
        .expiresAt(now.plusSeconds(expiryForRequest()));
    if (user.getOrganization() != null) {
      claims.claim("organization_id", user.getOrganization().getId());
      if (user.getOrganization().getCurrentAcademicYear() != null) {
        claims.claim("academic_year_id",
            user.getOrganization().getCurrentAcademicYear().getId());
      }
    }
    JwtClaimsSet jwtClaims = claims.build();
    String token =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), jwtClaims))
            .getTokenValue();
    return new LoginResponse(true, null, token, null, null, null, false, null);
  }

  public Instant refreshTokenExpiresAt() {
    long lifetime = isMobileRequest()
        ? mobileExpirySeconds
        : java.time.Duration.ofDays(7).getSeconds();
    return Instant.now().plusSeconds(lifetime);
  }

  public String issueSuperAdminAccessToken(String email) {
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject("1")
            .claim("role", "SUPER_ADMIN")
            .claim("email", email)
            .claim("active", true)
            .issuedAt(now)
            .expiresAt(now.plusSeconds(webExpirySeconds))
            .build();
    return encoder
        .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
        .getTokenValue();
  }

  private long expiryForRequest() {
    return isMobileRequest() ? mobileExpirySeconds : webExpirySeconds;
  }

  private boolean isMobileRequest() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request) {
      String client = request.getRequest().getHeader("X-Client-Platform");
      if ("mobile".equalsIgnoreCase(client)) return true;
      String agent = request.getRequest().getHeader("User-Agent");
      return agent != null && (agent.startsWith("Dart/") || agent.contains("Android")
          || agent.contains("iPhone") || agent.contains("iPad"));
    }
    return false;
  }
}
