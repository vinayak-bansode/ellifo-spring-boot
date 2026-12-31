package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Controller handling Online Tests UI page entry points and test-taking URLs.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class OnlineTestWebController {

  @GetMapping(value = "/online-tests", produces = MediaType.TEXT_HTML_VALUE)
  public String onlineTests(HttpServletRequest request, Model model) {
    populateOnlineTestModel("Online tests", "Create online tests and review student results.", "/online-tests/list", request, model);
    return "product/online-tests/online-tests";
  }

  @GetMapping(value = "/online-tests/form", produces = MediaType.TEXT_HTML_VALUE)
  @com.ellifo.backend.security.RequiresAnyPermission({"ADD_ONLINE_TEST", "EDIT_ONLINE_TEST"})
  public String testForm(@org.springframework.web.bind.annotation.RequestParam(required = false) Integer id,
      HttpServletRequest request, Model model) {
    populateOnlineTestModel(id == null ? "Create online test" : "Edit online test",
        "Prepare questions, preview formulas, and save your assessment.", "/online-tests/list", request, model);
    model.addAttribute("onlineTestId", id);
    model.addAttribute("breadcrumbParent", "Online tests");
    model.addAttribute("breadcrumbParentUrl", "/online-tests");
    return "product/online-tests/online-test-form";
  }

  @GetMapping(value = "/public/online-test/{publicToken}/take", produces = MediaType.TEXT_HTML_VALUE)
  public String takeOnlineTest(@PathVariable String publicToken, Model model) {
    model.addAttribute("publicToken", publicToken);
    return "product/online-tests/online-test-take";
  }

  private void populateOnlineTestModel(String title, String subtitle, String endpoint, HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", "online-tests");
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("isStudent", student);
    model.addAttribute("moduleNav", List.of());
  }

  private boolean isStudent() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && "STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"));
  }
}
