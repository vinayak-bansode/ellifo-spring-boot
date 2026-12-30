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
 * Controller handling Fee management UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class FeeWebController {

  @GetMapping(value = { "/fees", "/fee" }, produces = MediaType.TEXT_HTML_VALUE)
  public String feeDashboard(HttpServletRequest request, Model model) {
    populateFeeModel("Fee management", "Review fee structures, assignments, and collection activity.", "/fee/summary",
        "fees", request, model);
    return "product/fees/fees";
  }

  @GetMapping(value = "/fee/fee-structures", produces = MediaType.TEXT_HTML_VALUE)
  public String feeStructures(HttpServletRequest request, Model model) {
    populateFeeModel("Fee structures", "Configure the fees available for each class and academic year.",
        "/fee/structure", "fee-structures", request, model);
    return "product/fee-fee-structures/fee-fee-structures";
  }

  @GetMapping(value = "/fee/assign", produces = MediaType.TEXT_HTML_VALUE)
  public String assignFees(HttpServletRequest request, Model model) {
    populateFeeModel("Assign fees", "Assign a fee structure to students and review their balances.", "/fee/pending",
        "fee-assign", request, model);
    return "product/fee-assign/fee-assign";
  }

  @GetMapping(value = "/fee/collection", produces = MediaType.TEXT_HTML_VALUE)
  public String feeCollection(HttpServletRequest request, Model model) {
    populateFeeModel("Fee collection", "Record and review fee payments.", "/fee/pending", "fee-collection", request,
        model);
    return "product/fee-collection/fee-collection";
  }

  private void populateFeeModel(String title, String subtitle, String endpoint, String activeNav,
      HttpServletRequest request, Model model) {
    boolean student = isStudent();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", activeNav);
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
