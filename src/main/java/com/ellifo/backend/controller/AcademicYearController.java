package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.AcademicYearService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AcademicYearController extends OrganizationScopedController {
    private final AcademicYearService academicYearService;

    public AcademicYearController(CurrentUserService currentUserService, AcademicYearService academicYearService) {
        super(currentUserService);
        this.academicYearService = academicYearService;
    }

    @GetMapping("/academic-years")
    public ApiResponseDto<?> list(Authentication authentication) {
        return academicYearService.listByOrganization(organizationId(authentication));
    }
}
