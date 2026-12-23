package com.ellifo.backend;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApplicationIntegrationTest {
    @Autowired TestRestTemplate http;
    @Autowired UserRepository users;
    @Autowired OrganizationRepository organizations;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired EmailComponent emailComponent;
    @Autowired PdfComponent pdfComponent;
    @MockitoBean JavaMailSender mailSender;

    private static final String PASSWORD = "example-test-password";
    private User user;
    private Organization organization;

    @BeforeEach
    void setUp() {
        organization = new Organization();
        organization.setName("Example School");
        organization.setFeatures(Map.of("study_material", false, "ibdp_planner", true));
        organization.setExtraData(Map.of("custom", 42));
        organization = organizations.saveAndFlush(organization);

        user = new User();
        user.setFirstName("Demo");
        user.setLastName("Admin");
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPassword(encoder.encode(PASSWORD));
        user.setOrganization(organization);
        user.setPermissions(List.of("STUDY_MATERIAL_READ"));
        user.setNotificationPreferences(Map.of("push_enabled", true));
        user = users.saveAndFlush(user);
    }

    @Test
    void healthIsPublicAndProfileRequiresToken() {
        ResponseEntity<String> health = http.getForEntity("/auth/health", String.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getBody()).contains("UP");
        assertThat(http.getForEntity("/users/me", String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void validLoginReturnsJwtAndProtectedProfileWithoutSecrets() {
        ResponseEntity<LoginResponse> response = login(PASSWORD);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        LoginResponse token = response.getBody();
        assertThat(token).isNotNull();
        assertThat(token.accessToken()).isNotBlank();
        assertThat(token.refreshToken()).isNotBlank();
        ResponseEntity<UserProfileResponse> profile = getProfile(token.accessToken(), UserProfileResponse.class);
        assertThat(profile.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(profile.getBody().id()).isEqualTo(user.getId());
        assertThat(profile.getBody().organizationName()).isEqualTo("Example School");
        String raw = getProfile(token.accessToken(), String.class).getBody();
        assertThat(raw).doesNotContain("\"password\"", "fcmToken", "digitalSignature", "publicToken");
        assertThat(users.findById(user.getId()).orElseThrow().getLastLogin()).isNotNull();
    }

    @Test
    void wrongPasswordAndMalformedInputAreRejected() {
        assertThat(login("wrong-password").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(http.postForEntity("/auth/login", new LoginRequest("bad-email", "", null), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsTamperedExpiredAndWrongAudienceTokens() {
        String token = login(PASSWORD).getBody().accessToken();
        int signatureStart = token.lastIndexOf('.') + 1;
        char original = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart) + (original == 'A' ? 'B' : 'A') + token.substring(signatureStart + 1);
        assertThat(getProfile(tampered, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(getProfile(signedToken("test-api", Instant.now().minusSeconds(120)), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(getProfile(signedToken("wrong-api", Instant.now().plusSeconds(300)), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void deactivatedUserCannotLoginOrReuseTokenForProfile() {
        String token = login(PASSWORD).getBody().accessToken();
        user.setActive(false);
        users.saveAndFlush(user);
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(getProfile(token, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void jsonDefaultsPersistAndOrganizationDeletionIsSoft() {
        Organization saved = organizations.findById(organization.getId()).orElseThrow();
        assertThat(saved.getFeatures()).containsEntry("study_material", false);
        assertThat(saved.getExtraData()).containsEntry("custom", 42);
        assertThat(saved.getSubscriptionStatus()).isEqualTo(SubscriptionStatus.TRIAL);
        assertThat(saved.getPublicToken()).isNotBlank();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getTrial()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        User savedUser = users.findById(user.getId()).orElseThrow();
        assertThat(savedUser.getPermissions()).containsExactly("STUDY_MATERIAL_READ");
        assertThat(savedUser.getNotificationPreferences()).containsEntry("push_enabled", true);
        organizations.deleteById(organization.getId());
        organizations.flush();
        assertThat(organizations.findById(organization.getId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM organizations WHERE id = ? AND deleted_at IS NOT NULL",
                Integer.class, organization.getId())).isEqualTo(1);
        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void emailUsesDynamicRecipientAndEscapedTemplateData() throws Exception {
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
        emailComponent.send("recipient@example.com", "Welcome", "mail/welcome",
                Map.of("name", "<Demo>", "organizationName", "Example School"));
        verify(mailSender).send(message);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("recipient@example.com");
        assertThat(message.getSubject()).isEqualTo("Welcome");
        assertThat(message.getContent().toString()).contains("&lt;Demo&gt;", "Example School");
    }

    @Test
    void pdfTemplateRendererSubstitutesEscapedData() {
        String html = pdfComponent.renderHtml("<p th:text=\"${name}\">Placeholder</p>",
                Map.of("name", "<School>"));
        assertThat(html).contains("&lt;School&gt;").doesNotContain("Placeholder");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "RUN_PDF_TEST", matches = "true")
    void playwrightGeneratesActualPdf() {
        byte[] pdf = pdfComponent.generate("<html><body><h1 th:text=\"${name}\">Name</h1></body></html>",
                Map.of("name", "Example School"));
        assertThat(pdf.length).isGreaterThan(1000);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private String signedToken(String audience, Instant expiry) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("test-issuer").audience(List.of(audience))
                .subject(user.getId().toString()).issuedAt(expiry.minusSeconds(600)).expiresAt(expiry).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private ResponseEntity<LoginResponse> login(String password) {
        return http.postForEntity("/auth/login", new LoginRequest(user.getEmail(), password, organization.getId()), LoginResponse.class);
    }

    private <T> ResponseEntity<T> getProfile(String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange("/users/me", HttpMethod.GET, new HttpEntity<>(headers), type);
    }
}
