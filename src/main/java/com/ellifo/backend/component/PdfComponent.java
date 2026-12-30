package com.ellifo.backend.component;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ServiceWorkerPolicy;
import java.util.Map;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

@Component
public class PdfComponent {
  private final SpringTemplateEngine templateEngine;
  private Playwright playwright;
  private Browser browser;

  public PdfComponent() {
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
      browserContext.route("**/*", Route::abort);
      Page page = browserContext.newPage();
      page.setDefaultTimeout(15000);
      page.setContent(html);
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
