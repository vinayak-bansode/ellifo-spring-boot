package com.ellifo.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.security.RequestIdentityFilter;
import jakarta.servlet.ServletException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class RequestLoggingFilterTest {
  private final RequestLoggingFilter filter = new RequestLoggingFilter();
  private final OrganizationRepository organizations = mock(OrganizationRepository.class);
  private final Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

  @BeforeEach
  void attach() {
    logs.start();
    logger.addAppender(logs);
  }

  @AfterEach
  void cleanup() {
    SecurityContextHolder.clearContext();
    MDC.clear();
    logger.detachAppender(logs);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/product/assets/shared/theme.js",
      "/product/page-assets/auth/login.css", "/assets/logo.png",
      "/favicon/favicon.ico", "/favicon.ico"})
  void staticAssetsSkipLoggingAndStillReachTheChain(String path) throws Exception {
    for (String method : List.of("GET", "HEAD")) {
      var request = new MockHttpServletRequest(method, "/app" + path);
      request.setContextPath("/app");
      var response = new MockHttpServletResponse();
      MDC.put("trace", "existing");
      filter.doFilter(request, response, (req, res) -> {
        assertThat(MDC.getCopyOfContextMap()).containsOnlyKeys("trace");
        response.setStatus(204);
      });
      assertThat(response.getStatus()).isEqualTo(204);
      assertThat(logs.list).isEmpty();
      assertThat(MDC.getCopyOfContextMap()).containsOnlyKeys("trace");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"/", "/attendance", "/api/assets/42", "/api/report.css"})
  void pagesAndApisStillLog(String path) throws Exception {
    filter.doFilter(new MockHttpServletRequest("GET", path), new MockHttpServletResponse(),
        (req, res) -> {});
    assertThat(logs.list).hasSize(1);
    assertThat(logs.list.get(0).getFormattedMessage()).contains("HTTP 200 | GET " + path + " |");
  }

  @Test
  void logsAuthenticatedSchoolAndUserOnDeniedRequestAndRestoresContext() throws Exception {
    Jwt jwt = Jwt.withTokenValue("test").header("alg", "HS256").subject("42")
        .claim("email", "teacher@school.edu").claim("organization_id", 7).build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    when(organizations.findNameById(7)).thenReturn(Optional.of("Example School"));
    MDC.put("trace", "existing");
    var response = new MockHttpServletResponse();
    filter.doFilter(new MockHttpServletRequest("GET", "/attendance"), response,
        (request, result) -> new RequestIdentityFilter(organizations).doFilter(request, result,
            (innerRequest, innerResponse) -> {
              assertThat(MDC.get("school")).isEqualTo("Example School");
              response.setStatus(403);
            }));
    assertThat(logs.list).hasSize(1);
    var event = logs.list.get(0);
    assertThat(event.getFormattedMessage()).contains("HTTP 403", "GET /attendance");
    assertThat(event.getMDCPropertyMap()).containsEntry("school", "Example School")
        .containsEntry("schoolId", "7").containsEntry("user", "teacher@school.edu")
        .containsEntry("userId", "42");
    assertThat(MDC.getCopyOfContextMap()).containsOnlyKeys("trace");
  }

  @Test
  void anonymousRequestDoesNotReusePreviousIdentityOrLogQuerySecrets() throws Exception {
    MDC.put("user", "previous-user");
    var request = new MockHttpServletRequest("GET", "/public/missing");
    request.setQueryString("token=secret");
    filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {});
    assertThat(logs.list.get(0).getMDCPropertyMap()).containsEntry("user", "anonymous")
        .containsEntry("school", "unknown");
    assertThat(logs.list.get(0).getFormattedMessage()).doesNotContain("secret");
  }

  @Test
  void failureLogsServerErrorAndClearsContext() {
    assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/broken"),
        new MockHttpServletResponse(), (req, res) -> { throw new ServletException("failed"); }))
        .isInstanceOf(ServletException.class);
    assertThat(logs.list.get(0).getFormattedMessage()).contains("HTTP 500");
    assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
  }
}
