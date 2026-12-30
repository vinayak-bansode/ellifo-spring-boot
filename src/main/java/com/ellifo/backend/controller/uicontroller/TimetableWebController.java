package com.ellifo.backend.controller.uicontroller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller handling Timetable and Calendar UI page entry points.
 */
@Controller
@RequiredArgsConstructor
public class TimetableWebController {

  @GetMapping(value = { "/timetable", "/timetable/class", "/lecture-timetable" }, produces = MediaType.TEXT_HTML_VALUE)
  public String timetable(Authentication authentication) {
    return authenticatedPage(authentication, "product/timetable/calendar");
  }

  private String authenticatedPage(Authentication authentication, String view) {
    return authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken ? "redirect:/login" : view;
  }
}
