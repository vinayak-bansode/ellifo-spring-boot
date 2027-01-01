package com.ellifo.backend.component;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ServiceWorkerPolicy;
import java.util.Map;
import java.net.URI;
import java.io.IOException;
import com.ellifo.backend.service.LiveResourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaTypeFactory;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

@Component
public class PdfComponent {
  private static final String PDF_ORIGIN = "https://ellifo-pdf.invalid";
  private final LiveResourceService resources;
  private final SpringTemplateEngine templateEngine;
  private Playwright playwright;
  private Browser browser;

  public PdfComponent() {
    this(new LiveResourceService());
  }

  @Autowired
  public PdfComponent(LiveResourceService resources) {
    this.resources = resources;
    StringTemplateResolver resolver = new StringTemplateResolver();
    resolver.setTemplateMode(TemplateMode.HTML);
    resolver.setCacheable(false);
    templateEngine = new SpringTemplateEngine();
    templateEngine.setTemplateResolver(resolver);
  }

  // Templates must come from trusted application code, never an HTTP request.
  public String renderHtml(String htmlTemplate, Map<String, Object> data) {
    Context context = new Context();
    context.setVariables(data);
    return templateEngine.process(htmlTemplate, context);
  }

  public byte[] generate(String htmlTemplate, Map<String, Object> data) {
    String html = renderHtml(htmlTemplate, data);
    synchronized (this) {
      ensureBrowser();
      try (BrowserContext browserContext =
          browser.newContext(
              new Browser.NewContextOptions()
                  .setJavaScriptEnabled(false)
                  .setOffline(true)
                  .setServiceWorkers(ServiceWorkerPolicy.BLOCK))) {
      browserContext.route("**/*", route -> serveLocalResource(route, html));
      Page page = browserContext.newPage();
      page.setDefaultTimeout(15000);
      // A synthetic origin resolves /assets/... and relative CSS URLs locally.
      // All responses are fulfilled from trusted files; no network access is enabled.
      page.navigate(PDF_ORIGIN + "/");
      page.evaluate("() => document.fonts.ready.then(() => true)");
      // Remote resources remain blocked. Hide unavailable images rather than
      // printing broken-image icons and alt text over the report layout.
      page.evaluate("""
          () => document.querySelectorAll('img').forEach(image => {
            if (!image.complete || image.naturalWidth === 0) image.style.visibility = 'hidden';
          })
          """);
      return page.pdf(
          new Page.PdfOptions()
              .setFormat("A4")
              .setPrintBackground(true)
              .setPreferCSSPageSize(true));
      }
    }
  }

  private void serveLocalResource(Route route, String html) {
    try {
      URI uri = URI.create(route.request().url());
      if (!"https".equals(uri.getScheme()) || !"ellifo-pdf.invalid".equals(uri.getHost())
          || uri.getPort() != -1) {
        route.abort();
        return;
      }
      String path = uri.getPath();
      if ("/".equals(path) && "document".equals(route.request().resourceType())) {
        route.fulfill(new Route.FulfillOptions().setContentType("text/html").setBody(html));
        return;
      }
      if (!java.util.Set.of("stylesheet", "image", "font").contains(route.request().resourceType())) {
        route.abort();
        return;
      }
      String resourcePath = path.startsWith("/uploads/")
          ? path.substring(1) : "static/" + path.substring(1);
      var resource = resources.resolve(resourcePath);
      try (var input = resource.getInputStream()) {
        route.fulfill(new Route.FulfillOptions()
            .setContentType(MediaTypeFactory.getMediaType(path)
                .map(Object::toString).orElse("application/octet-stream"))
            .setBodyBytes(input.readAllBytes()));
      }
    } catch (IOException | IllegalArgumentException exception) {
      route.abort();
    }
  }

  @PostConstruct
  public synchronized void warmUp() {
    ensureBrowser();
  }

  @PreDestroy
  public synchronized void close() {
    if (browser != null) {
      browser.close();
      browser = null;
    }
    if (playwright != null) {
      playwright.close();
      playwright = null;
    }
  }

  private void ensureBrowser() {
    if (browser != null && browser.isConnected()) return;
    close();
    playwright = Playwright.create();
    browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
  }
}
