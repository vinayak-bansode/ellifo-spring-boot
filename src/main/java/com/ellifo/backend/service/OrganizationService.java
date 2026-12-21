package com.ellifo.backend.service;

import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OrganizationService {
    private final OrganizationRepository organizationRepository;
    private final AcademicYearRepository academicYearRepository;

    public Optional<Organization> findActive(Integer id) {
        if (id == null) return Optional.empty();
        return organizationRepository.findById(id).filter(Organization::isActive);
    }

    public AcademicYear findAcademicYear(Integer id, Integer organizationId) {
        return academicYearRepository.findByIdAndOrganization_Id(id, organizationId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Academic year not found"));
    }
}
