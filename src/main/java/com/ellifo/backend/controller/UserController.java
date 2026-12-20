package com.ellifo.backend.controller;

import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping("/api/me")
    public UserProfileResponse profile(Authentication authentication) {
        return userService.getProfile(Integer.valueOf(authentication.getName()));
    }
}
