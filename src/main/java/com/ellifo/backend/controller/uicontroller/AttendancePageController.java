package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StandardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class AttendancePageController {
  private final CurrentUserService currentUserService;
  private final StandardService standardService;

  @GetMapping(value = "/attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String attendanceHome(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    if (!isPersonalRole(authentication)) return "redirect:/attendance/class";
    return personalAttendancePage(model);
  }

  @GetMapping(value = "/attendance/class", produces = MediaType.TEXT_HTML_VALUE)
  public String classAttendancePage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    if (isPersonalRole(authentication)) return personalAttendancePage(model);
    return attendancePage(authentication, model, "class", "Class Attendance",
        "Mark daily general class attendance for all enrolled students.");
  }

  @GetMapping(value = "/attendance/subject", produces = MediaType.TEXT_HTML_VALUE)
  public String subjectAttendancePage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    if (isPersonalRole(authentication)) return personalAttendancePage(model);
    return attendancePage(authentication, model, "subject", "Subject Attendance",
        "Mark subject-wise student attendance for specific subjects.");
  }

  @GetMapping(value = "/attendance/reports", produces = MediaType.TEXT_HTML_VALUE)
  public String attendanceReportsPage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    if (isPersonalRole(authentication)) return personalAttendancePage(model);
    return attendancePage(authentication, model, "reports", "Attendance Reports",
        "Monthly attendance matrix, student reports and summaries.");
  }

  private boolean isPersonalRole(Authentication authentication) {
    return authentication.getAuthorities().stream()
        .map(authority -> authority.getAuthority().replaceFirst("^ROLE_", ""))
        .anyMatch(role -> role.equalsIgnoreCase("STUDENT") || role.equalsIgnoreCase("PARENT"));
  }

  private String personalAttendancePage(Model model) {
    model.addAttribute("pageTitle", "My Attendance");
    model.addAttribute("pageSubtitle", "View monthly attendance and daily details");
    model.addAttribute("attendanceMode", "personal");
    model.addAttribute("academicYearId", null);
    model.addAttribute("classes", java.util.List.of());
    return "product/attendance/class-attendance";
  }

  private String attendancePage(Authentication authentication, Model model, String mode,
      String title, String subtitle) {
    Integer userId = Integer.valueOf(authentication.getName());
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("attendanceMode", mode);
    model.addAttribute("academicYearId", currentUserService.academicYearId());
    model.addAttribute("classes", standardService.listForUser(userId).data());
    return "product/attendance/class-attendance";
  }
}
