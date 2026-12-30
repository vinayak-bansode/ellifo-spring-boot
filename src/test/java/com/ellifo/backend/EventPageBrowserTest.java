package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ellifo.backend.controller.uicontroller.EventWebController;
import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.security.ProductUiAccess;
import com.ellifo.backend.service.PublicDocumentVerificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.*;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.ui.ConcurrentModel;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

/** Runs the actual event assets against fixture API responses, without changing school data. */
@EnabledIfSystemProperty(named = "ui.browser.test", matches = "true")
class EventPageBrowserTest {
  private final ObjectMapper json = new ObjectMapper();
  private final EventWebController controller = new EventWebController(mock(PublicDocumentVerificationService.class));

  @Test
  void styledEventListExcludesHolidaysAndCreateAndEditSaveSuccessfully() throws Exception {
    var event = new LinkedHashMap<String, Object>(Map.of("id", 12, "title", "Sports Day", "type", "Event",
        "body", "<p>Sports activities</p>", "status", "Published", "start_date", "2026-12-30", "end_date", "2026-12-30"));
    List<String> errors = new ArrayList<>();
    List<String> writes = new ArrayList<>();
    try (var playwright = Playwright.create();
         var browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
         var context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1440, 1000))) {
      context.route("**/*", route -> {
        try {
          URI uri = URI.create(route.request().url());
          if (!"events.test".equals(uri.getHost())) { route.abort(); return; }
          String path = uri.getPath();
          if (path.startsWith("/api/")) {
            Object data = List.of();
            if (path.equals("/api/academic-planner/list")) data = Map.of("content", List.of(event,
                Map.of("id", 13, "title", "School notice", "type", "Announcement", "status", "Published"),
                Map.of("id", 14, "title", "Winter break", "type", "Holiday", "status", "Published")));
            else if (path.equals("/api/academic-planner/create") || path.equals("/api/academic-planner/12")) {
              if (route.request().postData() != null) {
                writes.add(route.request().method());
                event.putAll(json.readValue(route.request().postData(), Map.class));
              }
              data = event;
            }
            route.fulfill(new Route.FulfillOptions().setContentType("application/json")
                .setBody(json.writeValueAsString(Map.of("success", true, "data", data))));
          } else if (path.startsWith("/product/assets/") || path.startsWith("/product/page-assets/")) {
            Path root = Path.of(path.startsWith("/product/assets/") ? "src/main/app/static/assets" : "src/main/app").toAbsolutePath().normalize();
            String relative = path.replaceFirst("^/product/(page-assets|assets)/", "");
            Path file = root.resolve(relative).normalize();
            if (!file.startsWith(root) || !Files.isRegularFile(file)) { route.fulfill(new Route.FulfillOptions().setStatus(404)); return; }
            String contentType = path.endsWith(".js") ? "application/javascript" : path.endsWith(".css") ? "text/css" : "application/octet-stream";
            route.fulfill(new Route.FulfillOptions().setContentType(contentType).setPath(file));
          } else {
            route.fulfill(new Route.FulfillOptions().setContentType("text/html").setBody(render(path)));
          }
        } catch (Exception exception) { errors.add(exception.toString()); route.abort(); }
      });
      var page = context.newPage();
      page.onPageError(errors::add);
      page.navigate("http://events.test/events");
      page.locator("[data-module-body] tr").first().waitFor();
      assertThat(page.locator("[data-module-body] tr").count()).isEqualTo(2);
      assertThat(page.locator("[data-module-body]").innerText()).doesNotContain("Winter break");
      assertThat(page.locator("[data-module-add]").innerText()).contains("Add event / announcement");
      assertThat(page.evaluate("[...document.styleSheets].some(sheet => sheet.href?.endsWith('/events/events.css') && sheet.cssRules.length > 0)")).isEqualTo(true);
      assertThat(page.locator(".module-panel").evaluate("node => getComputedStyle(node).borderRadius")).isEqualTo("18px");
      Path screenshot = Path.of("target/event-verification/events.png");
      Files.createDirectories(screenshot.getParent());
      page.screenshot(new Page.ScreenshotOptions().setPath(screenshot).setFullPage(true));

      page.locator("[data-module-add]").click();
      page.waitForURL("**/events/new");
      page.locator("input[name=title]").fill("New school notice");
      page.waitForFunction("!document.querySelector('[data-event-save]').disabled");
      page.locator("[data-event-save]").click();
      page.waitForURL("**/events/12");
      page.waitForFunction("document.querySelector('[data-event-detail-title]').textContent === 'New school notice'");

      page.navigate("http://events.test/events");
      page.locator("[data-module-body] a[aria-label='Edit event']").first().click();
      page.waitForURL("**/events/12/edit");
      page.waitForFunction("!document.querySelector('[data-event-save]').disabled");
      assertThat(page.locator("input[name=title]").inputValue()).isEqualTo("New school notice");
      page.locator("input[name=title]").fill("Updated school notice");
      page.locator("[data-event-save]").click();
      page.waitForURL("**/events/12");
      page.waitForFunction("document.querySelector('[data-event-detail-title]').textContent === 'Updated school notice'");
      assertThat(writes).containsExactly("POST", "PUT");
      assertThat(errors).isEmpty();
    }
  }

  private String render(String path) {
    var servlet = new MockServletContext();
    var request = new MockHttpServletRequest(servlet); request.setRequestURI(path); request.setServerName("events.test");
    var model = new ConcurrentModel();
    String template;
    if (path.equals("/events/new")) template = controller.newEvent(model);
    else if (path.equals("/events/12/edit")) template = controller.editEvent(12, model);
    else if (path.equals("/events/12")) template = controller.eventDetail(12, model);
    else template = controller.events(request, model);
    model.addAttribute("currentPath", path);
    model.addAttribute("organizationName", "Fixture School"); model.addAttribute("displayName", "Administrator");
    model.addAttribute("roleLabel", "ADMIN"); model.addAttribute("academicYear", "2026-2027");
    var jwt = Jwt.withTokenValue("fixture").header("alg", "none").subject("1").claim("role", "ADMIN").build();
    model.addAttribute("uiAccess", new ProductUiAccess(new PermissionEvaluator(), new JwtAuthenticationToken(jwt, List.of())));
    var resolver = new FileTemplateResolver(); resolver.setPrefix("src/main/app/"); resolver.setSuffix(".html");
    resolver.setTemplateAliases(Map.of("product/fragments/shell", "fragments/shell", "product/fragments/toast", "fragments/toast"));
    var engine = new SpringTemplateEngine(); engine.setTemplateResolver(resolver);
    var webContext = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
        .buildExchange(request, new MockHttpServletResponse()));
    webContext.setVariables(model.asMap());
    return engine.process(template.replaceFirst("^product/", ""), webContext);
  }
}
