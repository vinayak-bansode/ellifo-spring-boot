package com.ellifo.backend.controller.uicontroller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller handling attendance management UI page entry points.
 */
@Controller
@RequiredArgsConstructor
public class AttendanceWebController {

  @GetMapping(value = "/attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String attendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-class", model);
  }

  @GetMapping(value = "/attendance/class", produces = MediaType.TEXT_HTML_VALUE)
  public String classAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-class", model);
  }

  @GetMapping(value = "/attendance/subject", produces = MediaType.TEXT_HTML_VALUE)
  public String subjectAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-subject", model);
  }

  @GetMapping(value = "/attendance/reports", produces = MediaType.TEXT_HTML_VALUE)
  public String attendanceReports(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-reports", model);
  }

  @GetMapping(value = "/class-attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String legacyClassAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-class", model);
  }

  @GetMapping(value = "/subject-attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String legacySubjectAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-subject", model);
  }

  private String attendancePage(Authentication authentication, String activeNav, Model model) {
    if (authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken)
      return "redirect:/login";
    model.addAttribute("activeNav", activeNav);
    return "product/attendance/class-attendance";
  }
}
