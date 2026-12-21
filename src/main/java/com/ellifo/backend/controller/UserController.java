package com.ellifo.backend.controller;

import com.ellifo.backend.dto.UsersResponseDto;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.OrganizationDataService;
import com.ellifo.backend.service.UserService;
import com.ellifo.backend.dto.UserProfileResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController extends OrganizationScopedController {
    private final OrganizationDataService dataService;
    private final UserService userService;

    public UserController(UserRepository users, OrganizationDataService dataService, UserService userService) {
        super(users);
        this.dataService = dataService;
        this.userService = userService;
    }

    @GetMapping("/users/")
    public UsersResponseDto list(Authentication authentication) {
        return new UsersResponseDto(true, dataService.users(organizationId(authentication)));
    }

    @GetMapping("/api/me")
    public UserProfileResponse profile(Authentication authentication) {
        return userService.getProfile(Integer.valueOf(authentication.getName()));
    }
}
