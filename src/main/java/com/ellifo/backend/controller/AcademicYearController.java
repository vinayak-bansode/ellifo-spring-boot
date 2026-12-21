package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.OrganizationDataService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AcademicYearController extends OrganizationScopedController {
    private final OrganizationDataService dataService;

    public AcademicYearController(UserRepository users, OrganizationDataService dataService) {
        super(users);
        this.dataService = dataService;
    }

    @GetMapping("/academic-years")
    public ApiResponseDto<?> list(Authentication authentication) {
        return ApiResponseDto.success(dataService.academicYears(organizationId(authentication)));
    }
}
