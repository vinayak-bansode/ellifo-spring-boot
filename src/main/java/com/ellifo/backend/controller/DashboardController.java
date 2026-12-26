package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.DashboardResponseDto;
import com.ellifo.backend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequiredArgsConstructor
public class DashboardController {
  private final DashboardService dashboardService;

  @GetMapping(value = "/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<DashboardResponseDto> dashboardApi(
      Authentication authentication, @RequestParam(required = false) String date) {
    return ApiResponseDto.success(
        "Dashboard data retrieved successfully",
        dashboardService.getDashboard(Integer.valueOf(authentication.getName()), date, authentication));
  }

}
