package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.OrganizationDataService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubjectController extends OrganizationScopedController {
    private final OrganizationDataService dataService;

    public SubjectController(UserRepository users, OrganizationDataService dataService) {
        super(users);
        this.dataService = dataService;
    }

    @GetMapping("/subjects")
    public ApiResponseDto<?> list(Authentication authentication) {
        return ApiResponseDto.success(dataService.subjects(organizationId(authentication)));
    }
}
