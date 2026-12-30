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
 * Controller handling School Transport UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class TransportWebController {

  @GetMapping(value = "/transport/live", produces = MediaType.TEXT_HTML_VALUE)
  public String liveTransport(HttpServletRequest request, Model model) {
    populateTransportModel("Live transport", "Monitor active school trips and their current progress.", "/transport/trips/active", request, model);
    return "product/transport-live/transport-live";
  }

  @GetMapping(value = "/transport/routes", produces = MediaType.TEXT_HTML_VALUE)
  public String transportRoutes(HttpServletRequest request, Model model) {
    populateTransportModel("Transport routes", "Manage route stops, assigned vehicles, drivers, and students.", "/transport/routes", request, model);
    return "product/transport-routes/transport-routes";
  }

  @GetMapping(value = "/transport/routes/form", produces = MediaType.TEXT_HTML_VALUE)
  public String routeForm(HttpServletRequest request, Model model) {
    populateTransportModel("Transport route", "Create or update a school transport route.", "/transport/routes", request, model);
    return "product/transport-routes-form/transport-routes-form";
  }

  @GetMapping(value = "/transport/routes/detail", produces = MediaType.TEXT_HTML_VALUE)
  public String routeDetail(HttpServletRequest request, Model model) {
    populateTransportModel("Route details", "Review route stops, vehicle, driver, and assigned students.", "/transport/routes", request, model);
    return "product/transport-routes-detail/transport-routes-detail";
  }

  @GetMapping(value = "/transport/vehicles", produces = MediaType.TEXT_HTML_VALUE)
  public String transportVehicles(HttpServletRequest request, Model model) {
    populateTransportModel("Transport vehicles", "Manage buses and vans and their school assignments.", "/transport/vehicles", request, model);
    return "product/transport-vehicles/transport-vehicles";
  }

  @GetMapping(value = "/transport/trips", produces = MediaType.TEXT_HTML_VALUE)
  public String transportTrips(HttpServletRequest request, Model model) {
    populateTransportModel("Transport trips", "Review scheduled and completed school trips.", "/transport/trips", request, model);
    return "product/transport-trips/transport-trips";
  }

  @GetMapping(value = "/transport/trips/detail", produces = MediaType.TEXT_HTML_VALUE)
  public String tripDetail(HttpServletRequest request, Model model) {
    populateTransportModel("Trip details", "Review a trip and its stop progress.", "/transport/trips", request, model);
    return "product/transport-trips-detail/transport-trips-detail";
  }

  @GetMapping(value = "/transport/students", produces = MediaType.TEXT_HTML_VALUE)
  public String studentTransport(HttpServletRequest request, Model model) {
    populateTransportModel("Student transport", "Manage route and stop assignments for students.", "/transport/assignments", request, model);
    return "product/transport-students/transport-students";
  }

  @GetMapping(value = "/transport/my-bus", produces = MediaType.TEXT_HTML_VALUE)
  public String myBus(HttpServletRequest request, Model model) {
    populateTransportModel("My bus", "View your assigned school transport route.", "/transport/my-transport", request, model);
    return "product/transport-my-bus/transport-my-bus";
  }

  private void populateTransportModel(String title, String subtitle, String baseEndpoint, HttpServletRequest request, Model model) {
    String path = request.getRequestURI();
    String endpoint = baseEndpoint;
    if (path.startsWith("/transport/routes/") || path.equals("/transport/trips/detail")) {
      String id = request.getParameter("id");
      if (id != null && id.matches("\\d+")) {
        endpoint += "/" + id;
      }
    }
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", "transport");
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
