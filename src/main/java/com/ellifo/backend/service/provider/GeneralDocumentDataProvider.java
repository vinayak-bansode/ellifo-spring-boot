package com.ellifo.backend.service.provider;

import com.ellifo.backend.service.TemplateDataProvider;
import java.util.Map;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * General student documents (ID cards, leaving certificates, bonafide and
 * certificates).
 */
@Component
@Order(1000)
public class GeneralDocumentDataProvider extends AbstractReportDataProvider implements TemplateDataProvider {

  public GeneralDocumentDataProvider(
      StudentImportExportService studentService,
      OrganizationRepository organizationRepository,
      UserRepository userRepository,
      AttendanceRepository attendanceRepository) {
    super(studentService, organizationRepository, userRepository, attendanceRepository);
  }

  @Override
  public boolean supportsTemplate(String key) {
    if (key == null) return false;
    String normalized = key.toLowerCase(Locale.ROOT).replace('\\', '/');
    return normalized.startsWith("id_card/")
        || normalized.startsWith("lc/")
        || normalized.startsWith("bf/")
        || normalized.startsWith("certificate/")
        || normalized.startsWith("certificates/")
        || normalized.startsWith("student");
  }

  @Override
  @org.springframework.transaction.annotation.Transactional(readOnly = true)
  public Map<String, Object> prepareTemplateData(String name, Map<String, Object> config,
      Integer studentId, Integer organizationId, Integer yearId) {
    Map<String, Object> data = prepareCommon(config, studentId, organizationId, yearId);
    String key = name == null ? "" : name.toLowerCase(Locale.ROOT).replace(".html", "");
    if (key.contains("lc/")) {
      Map<String, Object> lc = new LinkedHashMap<>();
      lc.put("leavingReason", config.getOrDefault("leavingReason", "Completed Course"));
      lc.put("conduct", config.getOrDefault("conduct", "Good"));
      lc.put("progress", config.getOrDefault("progress", "Satisfactory"));
      lc.put("remarks", config.getOrDefault("remarks", ""));
      lc.put("dateOfLeaving", config.getOrDefault("dateOfLeaving", LocalDate.now().toString()));
      data.put("lc", lc);
    }
    if (key.contains("bf/") || key.contains("bonafide")) {
      Map<String, Object> certificate = new LinkedHashMap<>();
      certificate.put("purpose", config.getOrDefault("purpose", "General Purpose"));
      certificate.put("issueDate", config.getOrDefault("issueDate", LocalDate.now().toString()));
      data.put("certificate", certificate);
    }
    return data;
  }
}
