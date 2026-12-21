package com.ellifo.backend.service;

import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final OrganizationService organizationService;

    public Optional<User> findUniqueByEmail(String email) {
        List<User> matches = userRepository.findAllByEmailIgnoreCase(email);
        return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
    }

    public boolean canAccess(User user) {
        return user.isActive() && (user.getOrganization() == null
                || organizationService.findActive(user.getOrganization().getId()).isPresent());
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Integer organizationId = user.getOrganization() == null ? null : user.getOrganization().getId();
        Optional<Organization> organization = organizationService.findActive(organizationId);
        if (!user.isActive() || (organizationId != null && organization.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return new UserProfileResponse(user.getId(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getUserType(), user.getRole(), organizationId,
                organization.map(Organization::getName).orElse(null),
                user.isVerified(), user.isMustChangePassword());
    }
}
