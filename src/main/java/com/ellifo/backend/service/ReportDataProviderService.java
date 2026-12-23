package com.ellifo.backend.service;

import java.util.List;
import java.util.Map;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Selects a template-owned data provider. Add a component for each new school
 * template family.
 */
@Service
@RequiredArgsConstructor
public class ReportDataProviderService {
    private final List<TemplateDataProvider> providers;

    public Map<String, Object> generate(
            String templateName,
            Map<String, Object> config,
            Integer studentId,
            Integer organizationId,
            Integer academicYearId) {
        String normalized = templateName == null ? "" : templateName.toLowerCase(Locale.ROOT);
        return providers.stream()
                .filter(provider -> provider.supportsTemplate(normalized))
                .findFirst()
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "No data provider is registered for template: " + templateName))
                .prepareTemplateData(templateName, config, studentId, organizationId, academicYearId);
    }
}
