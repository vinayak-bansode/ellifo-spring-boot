package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.dto.StandardResponseDto;
import com.ellifo.backend.service.StandardService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class AttendanceRouteController {
  private final StandardService standardService;

  @GetMapping(value = "/class-attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String classAttendancePage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    model.addAttribute("pageTitle", "Class Attendance");
    model.addAttribute("pageSubtitle", "Mark and review daily class attendance");
    model.addAttribute("attendanceMode", "class");
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    model.addAttribute("classes", classes);
    return "product/attendance/class-attendance";
  }

  @GetMapping(value = "/subject-attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String subjectAttendancePage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    model.addAttribute("pageTitle", "Subject Attendance");
    model.addAttribute("pageSubtitle", "Track lecture-wise subject attendance");
    model.addAttribute("attendanceMode", "subject");
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    model.addAttribute("classes", classes);
    return "product/attendance/class-attendance";
  }
}
