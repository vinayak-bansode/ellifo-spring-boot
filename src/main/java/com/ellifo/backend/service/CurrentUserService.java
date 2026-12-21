package com.ellifo.backend.service;

import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CurrentUserService {
    private final UserRepository userRepository;

    public User requireUser(Integer userId) {
        return userRepository.findByIdAndOrganization_Id(userId, organizationId())
                .orElseThrow(() -> new IllegalStateException("Authenticated user was not found"));
    }

    public Integer organizationId(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt) || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Validated JWT authentication is required");
        }
        Object value = jwt.getToken().getClaims().get("organization_id");
        if (value instanceof Number number) return number.intValue();
        throw new AccessDeniedException("Authenticated user has no organization");
    }

    public Integer organizationId() {
        return organizationId(SecurityContextHolder.getContext().getAuthentication());
    }

    public Integer userId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Validated authentication is required");
        }
        return Integer.valueOf(authentication.getName());
    }

    public String role() {
        if (!(SecurityContextHolder.getContext().getAuthentication()
                instanceof JwtAuthenticationToken jwt)) {
            throw new AccessDeniedException("Validated JWT authentication is required");
        }
        return jwt.getToken().getClaimAsString("role");
    }
}
