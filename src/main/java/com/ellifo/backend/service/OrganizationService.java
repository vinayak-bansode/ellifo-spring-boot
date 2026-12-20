package com.ellifo.backend.service;

import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OrganizationService {
    private final OrganizationRepository organizationRepository;

    public Optional<Organization> findActive(Integer id) {
        if (id == null) return Optional.empty();
        return organizationRepository.findById(id).filter(Organization::isActive);
    }
}
