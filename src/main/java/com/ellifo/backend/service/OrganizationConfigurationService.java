package com.ellifo.backend.service;

import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrganizationConfigurationService {
    private final OrganizationConfigurationRepository configurationRepository;
    private final CurrentUserService currentUserService;
    private final PermissionEvaluator permissionEvaluator;

    @Transactional(readOnly = true)
    public Map<String, Object> getByType(String configType) {
        if (!"weekday_config".equals(configType)) {
            permissionEvaluator.require(SecurityContextHolder.getContext().getAuthentication(),
                    "VIEW_ORG_CONFIG", false);
        }
        var configuration = configurationRepository.findByOrganization_IdAndConfigType(
                currentUserService.organizationId(), configType);
        if (configuration.isEmpty()) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("message", "Configuration not found");
            response.put("data", null);
            return response;
        }
        var config = configuration.get();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", config.getId());
        data.put("organization_id", currentUserService.organizationId());
        data.put("config_type", config.getConfigType());
        data.put("config_data", config.getConfigData());
        data.put("description", config.getDescription());
        data.put("is_active", config.isActive());
        data.put("created_by", config.getCreatedBy());
        data.put("updated_by", config.getUpdatedBy());
        data.put("created_at", config.getCreatedAt());
        data.put("updated_at", config.getUpdatedAt());
        return Map.of("success", true, "message", "Configuration retrieved successfully", "data", data);
    }
}
