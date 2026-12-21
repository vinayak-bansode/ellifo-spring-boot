package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class DashboardController {
        private final DashboardService dashboardService;

        @GetMapping("/dashboard")
        public ApiResponseDto<Map<String, Object>> dashboard(Authentication authentication,
                        @RequestParam(required = false) String date) {
                return ApiResponseDto.success("Dashboard data retrieved successfully",
                                dashboardService.getDashboard(Integer.valueOf(authentication.getName()), date));
        }
}
