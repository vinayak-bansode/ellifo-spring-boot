package com.ellifo.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.ellifo.backend.controller.uicontroller.HomeworkWebController;
import com.ellifo.backend.security.PermissionEvaluator;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.ui.Model;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

class ProductUiPermissionConfigTest {
  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  private HandlerInterceptor interceptor() {
    var registry = mock(InterceptorRegistry.class);
    new ProductUiPermissionConfig(new PermissionEvaluator()).addInterceptors(registry);
    var captor = ArgumentCaptor.forClass(HandlerInterceptor.class);
    verify(registry).addInterceptor(captor.capture());
    return captor.getValue();
  }

  private void signIn(String role, String... permissions) {
    var jwt = Jwt.withTokenValue("test").header("alg", "none").subject("1")
        .claim("role", role).claim("permissions", List.of(permissions)).build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
  }

  private HandlerMethod productPage() throws Exception {
    return new HandlerMethod(new HomeworkWebController(), "homework", HttpServletRequest.class, Model.class);
  }

  @Test
  void studentCannotBypassHiddenManagementLinksByEnteringUrl() throws Exception {
    signIn("STUDENT", "VIEW_HOMEWORK", "VIEW_STUDENT");
    var interceptor = interceptor();
    var handler = productPage();
    for (String path : List.of("/students/import-export", "/students/form", "/fee/assign", "/access-control")) {
      var request = new MockHttpServletRequest("GET", path);
      assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), handler))
          .as(path).isInstanceOf(AccessDeniedException.class);
    }
    assertThat(interceptor.preHandle(new MockHttpServletRequest("GET", "/homework/detail/12"),
        new MockHttpServletResponse(), handler)).isTrue();
  }

  @Test
  void formRequiresMatchingWriteActionAndApiHandlersAreUnaffected() throws Exception {
    signIn("TEACHER", "VIEW_LESSON_PLAN", "ADD_LESSON_PLAN");
    var interceptor = interceptor();
    var request = new MockHttpServletRequest("GET", "/lesson-plans/form");
    assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), productPage())).isTrue();
    request.addParameter("id", "7");
    var handler = productPage();
    assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), handler))
        .isInstanceOf(AccessDeniedException.class);
    assertThat(interceptor.preHandle(new MockHttpServletRequest("GET", "/api/lesson-plans"),
        new MockHttpServletResponse(), new Object())).isTrue();
  }
}
