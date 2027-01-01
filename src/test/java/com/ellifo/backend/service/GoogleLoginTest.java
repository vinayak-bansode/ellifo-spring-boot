package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.dto.GoogleLoginRequest;
import com.ellifo.backend.repository.*;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GoogleLoginTest {
  private final UserRepository users = mock(UserRepository.class);
  private AuthService service;
  private MockRestServiceServer google;

  @BeforeEach
  void setup() {
    service = new AuthService(mock(UserService.class), mock(AccessibleDataService.class),
        mock(PasswordEncoder.class), mock(JwtService.class), users,
        mock(OrganizationRepository.class), mock(AcademicYearRepository.class),
        mock(RefreshTokenRepository.class), mock(OtpRepository.class), mock(EmailComponent.class));
    var builder = RestClient.builder();
    google = MockRestServiceServer.bindTo(builder).build();
    ReflectionTestUtils.setField(service, "restClient", builder.build());
    ReflectionTestUtils.setField(service, "googleClientId", "configured-client");
    when(users.findAllByEmailIgnoreCase(anyString())).thenReturn(List.of());
  }

  @Test
  void tokenInfoStringVerifiedEmailIsAcceptedForTheConfiguredClient() {
    google.expect(requestTo("https://oauth2.googleapis.com/tokeninfo?id_token=id-fixture"))
        .andRespond(withSuccess("{\"aud\":\"configured-client\",\"email_verified\":\"true\",\"email\":\"person@example.test\"}", MediaType.APPLICATION_JSON));
    service.googleLogin(new GoogleLoginRequest("id-fixture", null, null));
    verify(users).findAllByEmailIgnoreCase("person@example.test");
    google.verify();
  }

  @Test
  void tokenForAnotherClientIsRejectedBeforeLookingUpAnAccount() {
    google.expect(requestTo("https://oauth2.googleapis.com/tokeninfo?id_token=id-fixture"))
        .andRespond(withSuccess("{\"aud\":\"other-client\",\"email_verified\":\"true\",\"email\":\"person@example.test\"}", MediaType.APPLICATION_JSON));
    assertThat(service.googleLogin(new GoogleLoginRequest("id-fixture", null, null)).success()).isFalse();
    verifyNoInteractions(users);
    google.verify();
  }

  @Test
  void accessTokenIsValidatedWithGoogleAndUnverifiedEmailIsRejected() {
    google.expect(requestTo("https://www.googleapis.com/oauth2/v3/userinfo"))
        .andExpect(header("Authorization", "Bearer access-fixture"))
        .andRespond(withSuccess("{\"email_verified\":false,\"email\":\"person@example.test\"}", MediaType.APPLICATION_JSON));
    assertThat(service.googleLogin(new GoogleLoginRequest(null, "access-fixture", null)).success()).isFalse();
    verifyNoInteractions(users);
    google.verify();
  }
}
