package com.ellifo.backend.service;

import java.util.Map;

/** Prepares the template context for one family of school documents. */
public interface TemplateDataProvider {
  boolean supportsTemplate(String templateName);

  Map<String, Object> prepareTemplateData(
      String templateName,
      Map<String, Object> config,
      Integer studentId,
      Integer organizationId,
      Integer academicYearId);
}
