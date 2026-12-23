package com.ellifo.backend.service;

import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Objects;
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

    /** Prepares all selected student contexts with each template provider's shared batch data. */
    public List<Map<String, Object>> generateBatch(
            String templateName,
            Map<String, Object> config,
            List<Integer> studentIds,
            Integer organizationId,
            Integer academicYearId) {
        TemplateDataProvider provider = providerFor(templateName);
        if (provider instanceof com.ellifo.backend.service.provider.AbstractReportDataProvider sharedProvider) {
            try {
                return sharedProvider.prepareBatch(templateName, config, studentIds, organizationId, academicYearId,
                        studentId -> prepareStudent(provider, templateName, config, studentId,
                                organizationId, academicYearId));
            } catch (Exception exception) {
                return studentIds.stream()
                        .map(studentId -> failedStudent(studentId, exception))
                        .toList();
            }
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (Integer studentId : studentIds)
            records.add(prepareStudent(provider, templateName, config, studentId, organizationId, academicYearId));
        return records;
    }

    private TemplateDataProvider providerFor(String templateName) {
        String normalized = templateName == null ? "" : templateName.toLowerCase(Locale.ROOT);
        return providers.stream().filter(provider -> provider.supportsTemplate(normalized)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "No data provider is registered for template: " + templateName));
    }

    private Map<String, Object> prepareStudent(
            TemplateDataProvider provider, String templateName, Map<String, Object> config,
            Integer studentId, Integer organizationId, Integer academicYearId) {
        try {
            return provider.prepareTemplateData(templateName, config, studentId, organizationId, academicYearId);
        } catch (Exception exception) {
            return failedStudent(studentId, exception);
        }
    }

    private Map<String, Object> failedStudent(Integer studentId, Exception exception) {
        Map<String, Object> failure = new LinkedHashMap<>();
        failure.put("studentId", studentId);
        failure.put("__providerError", Objects.toString(exception.getMessage(), "Template data preparation failed"));
        return failure;
    }
}
