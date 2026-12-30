package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

class EmbeddedLessonPlanTemplateTest {
  @Test
  void embeddedFormRendersWithoutLoadingTheSurroundingSchoolShell() {
    var resolver = new FileTemplateResolver();
    resolver.setPrefix("src/main/app/");
    resolver.setSuffix(".html");
    resolver.setTemplateAliases(Map.of("product/fragments/toast", "fragments/toast"));
    var engine = new SpringTemplateEngine();
    engine.setTemplateResolver(resolver);
    var servletContext = new MockServletContext();
    var request = new MockHttpServletRequest(servletContext);
    request.setRequestURI("/lesson-plans/form");
    var exchange = JakartaServletWebApplication.buildApplication(servletContext)
        .buildExchange(request, new MockHttpServletResponse());
    var context = new WebContext(exchange, Locale.ENGLISH, Map.of(
        "embedded", true, "pageTitle", "Create lesson plan", "activeNav", "lesson-plans"));

    var html = engine.process("lesson-plans/lesson-plan-form", context);

    assertThat(html).contains("lesson-form-embedded", "data-plan-form", "data-form-class", "data-form-save");
    assertThat(html).doesNotContain("class=\"sidebar\"", "class=\"topbar\"");
  }
}
