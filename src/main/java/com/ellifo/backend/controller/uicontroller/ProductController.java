package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Shell MVC entry points for website routes, platform landing pages, dashboard shell, and error pages.
 * All domain-specific UI routes are handled cleanly by dedicated web controllers.
 */
@Controller
@RequiredArgsConstructor
public class ProductController {

  private final WebsiteUiController websiteUiController;
  private final ProductErrorController productErrorController;

  @GetMapping("/")
  public String websiteHome(HttpServletRequest request, Authentication authentication, Model model) {
    return websiteUiController.home(request, authentication, model);
  }

  @GetMapping({
      "/{publicPage:[a-zA-Z0-9._-]+}",
      "/assets/{*publicAssetPath}",
      "/blog/{*publicBlogPath}",
      "/favicon/{*publicFaviconPath}"
  })
  public String publicWebsitePath(HttpServletRequest request) {
    return websiteUiController.publicWebsiteRedirect(request);
  }

  @GetMapping({ "/product", "/product/" })
  public String productHome(Authentication authentication) {
    return authentication == null || authentication instanceof AnonymousAuthenticationToken
        ? "redirect:/login"
        : "redirect:/dashboard";
  }

  @GetMapping("/product/dashboard")
  public String dashboard(Authentication authentication, Model model) {
    return "redirect:/dashboard";
  }

  @GetMapping(value = "/dashboard", produces = MediaType.TEXT_HTML_VALUE)
  public String dashboardPage(Authentication authentication) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
      return "redirect:/login";
    }
    return "product/dashboard/dashboard";
  }

  @RequestMapping(value = "/error", produces = MediaType.TEXT_HTML_VALUE)
  public String error(HttpServletRequest request, Model model) {
    return productErrorController.error(request, model);
  }
}
