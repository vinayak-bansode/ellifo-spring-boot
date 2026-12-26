package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.DashboardResponseDto;
import com.ellifo.backend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequiredArgsConstructor
public class DashboardController {
  private final DashboardService dashboardService;

  @GetMapping(value = "/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<DashboardResponseDto> dashboardApi(
      Authentication authentication, @RequestParam(required = false) String date) {
    return ApiResponseDto.success(
        "Dashboard data retrieved successfully",
        dashboardService.getDashboard(Integer.valueOf(authentication.getName()), date));
  }

  @GetMapping(value = "/dashboard", produces = MediaType.TEXT_HTML_VALUE)
  public String dashboardPage(Authentication authentication, Model model) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
      return "redirect:/login";
    }
    Jwt jwt = jwtAuthentication.getToken();
    DashboardResponseDto dashboard = dashboardService.getDashboard(
        Integer.valueOf(jwt.getSubject()), null);
    model.addAttribute("productUser", jwt.getClaims());
    model.addAttribute("dashboard", dashboard);
    return "product/dashboard/dashboard";
  }
}
