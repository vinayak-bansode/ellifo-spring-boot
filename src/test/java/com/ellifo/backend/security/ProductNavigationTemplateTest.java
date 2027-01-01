package com.ellifo.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

class ProductNavigationTemplateTest {
  @Test
  void studentTabsUseServerRouteDecisionsToGuardNavigation() {
    var resolver = new FileTemplateResolver();
    resolver.setPrefix("src/main/app/");
    resolver.setSuffix(".html");
    var engine = new SpringTemplateEngine();
    engine.setTemplateResolver(resolver);
    for (String template : List.of("students/students", "students/student-tools")) {
      for (String role : List.of("TEACHER", "ADMIN")) {
        var servlet = new MockServletContext();
        var request = new MockHttpServletRequest(servlet);
        request.setRequestURI("/students");
        var context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
            .buildExchange(request, new MockHttpServletResponse()));
        var jwt = Jwt.withTokenValue("test").header("alg", "none").subject("1")
            .claim("role", role).claim("permissions", List.of("VIEW_STUDENT", "EDIT_SUBJECT")).build();
        var access = new ProductUiAccess(new PermissionEvaluator(), new JwtAuthenticationToken(jwt, List.of()));
        context.setVariable("uiAccess", access);
        context.setVariable("roleLabel", role);
        context.setVariable("toolMode", "electives");
        String html = engine.process(template, Set.of("nav.student-tabs"), context);
        for (String route : List.of("/students", "/students/import-export", "/students/move-shift", "/students/electives")) {
          var anchor = java.util.regex.Pattern.compile("<a\\b[^>]*href=\"" + route + "\"[^>]*>").matcher(html);
          assertThat(anchor.find()).as(template + " " + route).isTrue();
          assertThat(anchor.group()).contains("data-navigation-denied=\"" + !access.route(route) + "\"");
        }
      }
    }
  }

  @Test
  void calendarPagesKeepTheirTopbarViewSwitches() {
    var resolver = new FileTemplateResolver();
    resolver.setPrefix("src/main/app/");
    resolver.setSuffix(".html");
    var engine = new SpringTemplateEngine();
    engine.setTemplateResolver(resolver);
    var pages = java.util.Map.of(
        "Homework", "data-homework-view",
        "Assessments and exams", "data-assessment-view",
        "Lesson plans", "data-module-calendar-view",
        "Timetable", "data-view");
    for (var page : pages.entrySet()) {
      var servlet = new MockServletContext();
      var request = new MockHttpServletRequest(servlet);
      request.setRequestURI("/dashboard");
      var context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
          .buildExchange(request, new MockHttpServletResponse()));
      var jwt = Jwt.withTokenValue("test").header("alg", "none").subject("1")
          .claim("role", "ADMIN").build();
      context.setVariable("uiAccess", new ProductUiAccess(new PermissionEvaluator(),
          new JwtAuthenticationToken(jwt, List.of())));
      context.setVariable("title", page.getKey());
      context.setVariable("subtitle", "Test subtitle");
      context.setVariable("displayName", "Administrator");
      context.setVariable("roleLabel", "Admin");
      context.setVariable("organizationName", "School");
      context.setVariable("profileEmail", "admin@example.test");
      String html = engine.process("fragments/shell", Set.of("topbar"), context);
      assertThat(html).as(page.getKey())
          .contains(page.getValue() + "=\"calendar\"", page.getValue() + "=\"list\"");
      if (page.getKey().equals("Timetable")) {
        assertThat(html).contains("data-timetable-tab=\"class\"", "data-timetable-tab=\"lecture\"");
      }
    }
  }

  @Test
  void studentSidebarRendersPersonalLinksWithoutManagementLinks() {
    var servlet = new MockServletContext();
    var request = new MockHttpServletRequest(servlet);
    request.setRequestURI("/homework");
    var exchange = JakartaServletWebApplication.buildApplication(servlet)
        .buildExchange(request, new MockHttpServletResponse());
    var context = new WebContext(exchange);
    var jwt = Jwt.withTokenValue("test").header("alg", "none").subject("1")
        .claim("role", "STUDENT").claim("permissions", List.of("VIEW_STUDENT", "VIEW_ATTENDANCE",
            "VIEW_HOMEWORK", "SUBMIT_HOMEWORK", "VIEW_FEE", "VIEW_ONLINE_TEST", "VIEW_EXAM",
            "VIEW_STUDY_MATERIAL", "VIEW_LESSON_PLAN", "VIEW_EVENT", "VIEW_SUBJECT")).build();
    context.setVariable("uiAccess", new ProductUiAccess(new PermissionEvaluator(), new JwtAuthenticationToken(jwt, List.of())));
    context.setVariable("roleLabel", "Student");
    context.setVariable("active", "homework");
    context.setVariable("currentPath", "/homework");
    context.setVariable("organizationName", "School");
    context.setVariable("uiNavigation", List.of());
    var resolver = new FileTemplateResolver();
    resolver.setPrefix("src/main/app/");
    resolver.setSuffix(".html");
    var engine = new SpringTemplateEngine();
    engine.setTemplateResolver(resolver);
    String html = engine.process("fragments/shell", Set.of("sidebar"), context);
    assertThat(html).contains("href=\"/subjects/manage\"", "href=\"/homework\"", "href=\"/study-materials\"", "href=\"/lesson-plans\"",
        "href=\"/events\"", "href=\"/holidays\"", "href=\"/attendance\"", "href=\"/fee/collection\"",
        "href=\"/transport/my-bus\"", "href=\"/my-syllabus\"", ">Syllabus</span>", ">Fee</span>",
        "SUBMIT_HOMEWORK", "permissions.js")
        .doesNotContain("href=\"/teachers\"", "href=\"/students/import-export\"", "href=\"/fee/assign\"",
            "href=\"/attendance/class\"", "href=\"/access-control\"", "href=\"/transport/routes\"",
            ">Syllabus Library</span>", ">Fee Management</span>");
  }
}
