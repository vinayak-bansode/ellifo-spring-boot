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

/**
 * Controller handling School Reports, Audit History, and Billing UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class ReportsWebController {

  @GetMapping(value = "/reports", produces = MediaType.TEXT_HTML_VALUE)
  public String reports(HttpServletRequest request, Model model) {
    populateReportsModel("Reports", "Review generated school reports and download completed files.", "/reports/list", "", "reports", request, model);
    return "product/reports/reports";
  }

  @GetMapping(value = "/history", produces = MediaType.TEXT_HTML_VALUE)
  public String history(HttpServletRequest request, Model model) {
    populateReportsModel("Activity history", "Review recent school activity and administrative changes.", "",
        "Activity history is unavailable because the existing REST API does not expose a general activity-history endpoint.", "history", request, model);
    return "product/history/history";
  }

  @GetMapping(value = "/billing", produces = MediaType.TEXT_HTML_VALUE)
  public String billing(HttpServletRequest request, Model model) {
    populateReportsModel("Billing", "Review subscription and billing information for your school.", "",
        "Billing is unavailable because no billing or payment provider API is configured.", "billing", request, model);
    return "product/billing/billing";
  }

  private void populateReportsModel(String title, String subtitle, String endpoint, String unavailableReason, String activeNav, HttpServletRequest request, Model model) {
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", unavailableReason);
    model.addAttribute("activeNav", activeNav);
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("isStudent", isStudent());
    model.addAttribute("moduleNav", List.of());
  }

  private boolean isStudent() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && "STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"));
  }
}
