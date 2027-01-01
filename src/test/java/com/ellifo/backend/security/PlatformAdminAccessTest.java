package com.ellifo.backend.security;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class PlatformAdminAccessTest {
  private final UserRepository users = mock(UserRepository.class);
  private final OrganizationRepository organizations = mock(OrganizationRepository.class);
  private final PlatformAdminAccess access = new PlatformAdminAccess(users, organizations, "ellifo.com");
  private final Organization school = new Organization();
  private final User user = new User();
  private final MockHttpServletRequest request = new MockHttpServletRequest();

  @BeforeEach
  void setup() {
    school.setId(5); school.setSlug("aps"); school.setActive(true);
    user.setId(29); user.setEmail("area.xperties@gmail.com"); user.setActive(true); user.setOrganization(school);
    when(users.findById(29)).thenReturn(Optional.of(user));
    when(organizations.findById(5)).thenReturn(Optional.of(school));
    request.setServerName("aps.ellifo.com"); request.addHeader("Host", "aps.ellifo.com");
  }

  private JwtAuthenticationToken authentication(String email, Integer organizationId, Instant expiry) {
    var builder = Jwt.withTokenValue("fixture").header("alg", "HS256").subject("29")
        .claim("email", email).claim("role", "ADMIN").issuedAt(Instant.now().minusSeconds(60)).expiresAt(expiry);
    if (organizationId != null) builder.claim("organization_id", organizationId);
    return new JwtAuthenticationToken(builder.build(), List.of());
  }

  private JwtAuthenticationToken authentication() {
    return authentication(user.getEmail(), 5, Instant.now().plusSeconds(300));
  }

  @ParameterizedTest
  @ValueSource(strings = {"vinayakbansode5@gmail.com", "area.xperties@gmail.com"})
  void allowsNamedAccountWithNormalSchoolAuthenticationOnAps(String email) {
    user.setEmail(email);
    assertThat(access.allowed(authentication(), request)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"app.ellifo.com", "vb.ellifo.com", "other.ellifo.com", "ellifo.com", "aps.ellifo.com.evil.example"})
  void otherHostsCannotUseThePanel(String host) {
    request.setServerName(host); request.removeHeader("Host"); request.addHeader("Host", host);
    assertThat(access.allowed(authentication(), request)).isFalse();
  }

  @Test
  void deniesOtherEmailsAndAnEmailThatDoesNotMatchTheAuthenticatedDatabaseAccount() {
    assertThat(access.allowed(authentication("other@example.com", 5, Instant.now().plusSeconds(300)), request)).isFalse();
    assertThat(access.allowed(authentication("vinayakbansode5@gmail.com", 5, Instant.now().plusSeconds(300)), request)).isFalse();
  }

  @Test
  void rejectsAnotherSchoolAndMissingOrIncorrectOrganizationClaims() {
    school.setSlug("another-school"); assertThat(access.allowed(authentication(), request)).isFalse();
    school.setSlug("aps");
    assertThat(access.allowed(authentication(user.getEmail(), null, Instant.now().plusSeconds(300)), request)).isFalse();
    assertThat(access.allowed(authentication(user.getEmail(), 6, Instant.now().plusSeconds(300)), request)).isFalse();
  }

  @Test
  void checksCurrentUserAndSchoolStatusOnEveryRequest() {
    assertThat(access.allowed(authentication(), request)).isTrue();
    user.setActive(false); assertThat(access.allowed(authentication(), request)).isFalse();
    user.setActive(true); school.setActive(false); assertThat(access.allowed(authentication(), request)).isFalse();
    school.setActive(true); school.setDeletedAt(Instant.now()); assertThat(access.allowed(authentication(), request)).isFalse();
  }

  @Test
  void deniesExpiredSessionsAndPendingPasswordChanges() {
    assertThat(access.allowed(authentication(user.getEmail(), 5, Instant.now().minusSeconds(1)), request)).isFalse();
    user.setMustChangePassword(true); assertThat(access.allowed(authentication(), request)).isFalse();
  }

  @Test
  void rejectsHostSpoofingAndRequestsFromOtherBrowserOrigins() {
    request.removeHeader("Host"); request.addHeader("Host", "app.ellifo.com");
    assertThat(access.allowed(authentication(), request)).isFalse();
    request.removeHeader("Host"); request.addHeader("Host", "aps.ellifo.com");
    request.addHeader("Origin", "https://other.ellifo.com");
    assertThat(access.allowed(authentication(), request)).isFalse();
    request.removeHeader("Origin"); request.addHeader("Origin", "https://aps.ellifo.com");
    assertThat(access.allowed(authentication(), request)).isTrue();
  }

  @Test
  void failsClosedWithoutAuthenticationOrARequestContext() {
    assertThat(access.allowed(null, request)).isFalse();
    assertThatThrownBy(() -> access.require(authentication())).isInstanceOf(AccessDeniedException.class);
  }
}
