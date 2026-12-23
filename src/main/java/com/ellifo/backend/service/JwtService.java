package com.ellifo.backend.service;

import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.entity.User;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
  private final JwtEncoder encoder;
  private final String issuer;
  private final String audience;
  private final long expirySeconds;

  public JwtService(
      JwtEncoder encoder,
      @Value("${app.jwt.issuer}") String issuer,
      @Value("${app.jwt.audience}") String audience,
      @Value("${app.jwt.expiry-seconds}") long expirySeconds) {
    if (expirySeconds <= 0 || expirySeconds > 86400) {
      throw new IllegalArgumentException("JWT_EXPIRY_SECONDS must be between 1 and 86400");
    }
    this.encoder = encoder;
    this.issuer = issuer;
    this.audience = audience;
    this.expirySeconds = expirySeconds;
  }

  public LoginResponse issue(User user, AccessibleDataService.StandardScope scope) {
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject(user.getId().toString())
            .claim("role", user.getRole())
            .claim("email", user.getEmail())
            .claim("permissions", user.getPermissions() == null ? List.of() : user.getPermissions())
            .claim("active", user.isActive())
            .claim("accessible_standard_ids", scope.standardIds())
            .claim("accessible_student_ids", scope.studentIds())
            .claim("accessible_student_standard_ids", scope.studentStandardIds())
            .claim(
                "organization_id",
                user.getOrganization() == null ? null : user.getOrganization().getId())
            .claim(
                "academic_year_id",
                user.getOrganization() == null || user.getOrganization().getCurrentAcademicYear() == null
                    ? null
                    : user.getOrganization().getCurrentAcademicYear().getId())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(expirySeconds))
            .build();
    String token =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    return new LoginResponse(true, null, token, null, null, null, false, null);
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
            .expiresAt(now.plusSeconds(expirySeconds))
            .build();
    return encoder
        .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
        .getTokenValue();
  }
}
