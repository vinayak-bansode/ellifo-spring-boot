package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.service.PublicDocumentVerificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * Controller handling events, announcements, academic planner, holidays UI forms, and document verification public routes.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class EventWebController {

  private final PublicDocumentVerificationService verificationService;

  @GetMapping(value = "/events", produces = MediaType.TEXT_HTML_VALUE)
  public String events(HttpServletRequest request, Model model) {
    populateEventModel("Events and announcements", "Manage school events and announcements for the academic calendar.", "/academic-planner/list?type=All&page=1&limit=500", "events", request, model);
    return "product/events/events";
  }

  @GetMapping(value = { "/academic-planner", "/academic-planner/list", "/events/list", "/announcements", "/announcements/list" }, produces = MediaType.TEXT_HTML_VALUE)
  public String legacyEventList() {
    return "redirect:/events";
  }

  @GetMapping(value = "/academic-planner/form", produces = MediaType.TEXT_HTML_VALUE)
  public String legacyEventForm(@RequestParam(required = false) Integer id) {
    return id == null ? "redirect:/events/new" : "redirect:/events/" + id + "/edit";
  }

  @GetMapping(value = "/academic-planner/detail", produces = MediaType.TEXT_HTML_VALUE)
  public String academicPlannerDetail(@RequestParam(required = false) Integer id) {
    return id == null ? "redirect:/events" : "redirect:/events/" + id;
  }

  @GetMapping(value = "/holidays", produces = MediaType.TEXT_HTML_VALUE)
  public String holidays(HttpServletRequest request, Model model) {
    populateEventModel("Holidays", "Review holidays and important dates in the school calendar.", "/academic-planner/list?type=Holiday&status=Published&page=1&limit=500", "holidays", request, model);
    return "product/holidays/holidays";
  }

  @GetMapping(value = "/events/new", produces = MediaType.TEXT_HTML_VALUE)
  public String newEvent(Model model) {
    model.addAttribute("pageTitle", "Create event or announcement");
    model.addAttribute("pageSubtitle", "Compose a message and choose its audience.");
    model.addAttribute("activeNav", "events");
    model.addAttribute("eventId", null);
    return "product/events/event-form";
  }

  @GetMapping(value = "/events/{id}/edit", produces = MediaType.TEXT_HTML_VALUE)
  public String editEvent(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Edit event or announcement");
    model.addAttribute("pageSubtitle", "Update the message, dates, and audience.");
    model.addAttribute("activeNav", "events");
    model.addAttribute("eventId", id);
    return "product/events/event-form";
  }

  @GetMapping(value = "/events/{id}", produces = MediaType.TEXT_HTML_VALUE)
  public String eventDetail(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Event or announcement details");
    model.addAttribute("pageSubtitle", "Review the published message and event information.");
    model.addAttribute("activeNav", "events");
    model.addAttribute("eventId", id);
    return "product/events/event-detail";
  }

  @GetMapping(value = "/public/verify/{token}", produces = MediaType.TEXT_HTML_VALUE)
  public String publicVerification(@PathVariable String token, Model model, HttpServletResponse response) {
    try {
      model.addAttribute("verification", verificationService.verify(token));
      model.addAttribute("notFound", false);
    } catch (ResponseStatusException exception) {
      if (exception.getStatusCode().value() != 404) throw exception;
      model.addAttribute("notFound", true);
      response.setStatus(HttpServletResponse.SC_NOT_FOUND);
    }
    return "public/verify";
  }

  private void populateEventModel(String title, String subtitle, String endpoint, String activeNav, HttpServletRequest request, Model model) {
    String path = request.getRequestURI();
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", path.startsWith("/academic-planner/") ? path.substring("/academic-planner/".length()) : "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", activeNav);
    model.addAttribute("currentPath", path);
    model.addAttribute("isStudent", isStudent());
    model.addAttribute("moduleNav", List.of());
  }

  private boolean isStudent() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && "STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"));
  }
}
