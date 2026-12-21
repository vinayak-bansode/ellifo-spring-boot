package com.ellifo.backend.controller;

import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import org.springframework.security.core.Authentication;

abstract class OrganizationScopedController {
    private final UserRepository userRepository;

    OrganizationScopedController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    protected Integer organizationId(Authentication authentication) {
        User user = userRepository.findById(Integer.valueOf(authentication.getName())).orElseThrow();
        if (user.getOrganization() == null) {
            throw new IllegalStateException("User has no organization");
        }
        return user.getOrganization().getId();
    }
}
