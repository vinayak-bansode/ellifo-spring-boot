package com.ellifo.backend.component;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ServiceWorkerPolicy;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.util.Map;

@Component
public class PdfComponent {
    private final SpringTemplateEngine templateEngine;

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

        // Each invocation owns its Playwright objects; no cross-thread browser sharing.
        try (Playwright playwright = Playwright.create();
                Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
                BrowserContext browserContext = browser.newContext(new Browser.NewContextOptions()
                        .setJavaScriptEnabled(false)
                        .setOffline(true)
                        .setServiceWorkers(ServiceWorkerPolicy.BLOCK))) {
            browserContext.route("**/*", Route::abort);
            Page page = browserContext.newPage();
            page.setDefaultTimeout(15000);
            page.setContent(html);
            return page.pdf(new Page.PdfOptions()
                    .setFormat("A4")
                    .setPrintBackground(true)
                    .setPreferCSSPageSize(true));
        }
    }
}
