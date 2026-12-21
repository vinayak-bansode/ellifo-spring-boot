package com.ellifo.backend.controller;

import com.ellifo.backend.entity.User;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;
    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    public ApiResponseDto<Map<String, Object>> dashboard(Authentication authentication,
                                                         @RequestParam(required = false) String date) {
        Integer userId = Integer.valueOf(authentication.getName());
        User user = userRepository.findById(userId).orElseThrow();
        Integer organizationId = user.getOrganization() == null
                ? null : user.getOrganization().getId();
        return ApiResponseDto.success("Dashboard data retrieved successfully",
                dashboardService.getDashboard(userId, organizationId, date));
    }
}
