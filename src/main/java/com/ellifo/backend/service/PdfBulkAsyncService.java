package com.ellifo.backend.service;

import com.ellifo.backend.constants.GeneratedDocumentStatus;
import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.entity.GeneratedDocument;
import com.ellifo.backend.repository.GeneratedDocumentRepository;
import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.Template;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Runs bulk PDF work outside the request thread and records failures per document. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfBulkAsyncService {
  private final PdfComponent pdfComponent;
  private final GeneratedDocumentRepository generatedDocumentRepository;
  private final ReportDataProviderService reportDataProviderService;
  private final DocumentTemplateResourceService templateResources;
  private final Handlebars handlebars = new Handlebars();

  @Async
  public void processRecords(
      List<Map<String, Object>> records,
      String templateName,
      String templateType,
      Integer userId,
      Integer organizationId,
      Integer academicYearId,
      String bulkRequestId) {
    processRecords(
        records,
        templateName,
        templateType,
        userId,
        organizationId,
        academicYearId,
        bulkRequestId,
        null,
        Map.of());
  }

  @Async
  public void processRecords(
      List<Map<String, Object>> records,
      String templateName,
      String templateType,
      Integer userId,
      Integer organizationId,
      Integer academicYearId,
      String bulkRequestId,
      Integer templateId,
      Map<String, Object> requestPayload) {
    List<GeneratedDocument> documents = generatedDocumentRepository.saveAll(
        processingDocuments(records, templateType, userId, organizationId, academicYearId,
            templateId, bulkRequestId, requestPayload));
    for (int index = 0; index < documents.size(); index++) {
      renderAndStoreDocument(documents.get(index), records.get(index), templateName, bulkRequestId);
    }
    generatedDocumentRepository.saveAll(documents);
  }

  /** Creates the pending database rows before any asynchronous PDF rendering begins. */
  private List<GeneratedDocument> processingDocuments(
      List<Map<String, Object>> records,
      String templateType,
      Integer userId,
      Integer organizationId,
      Integer academicYearId,
      Integer templateId,
      String bulkRequestId,
      Map<String, Object> requestPayload) {
    List<GeneratedDocument> documents = new ArrayList<>();
    for (Map<String, Object> record : records) {
      Integer referenceId = referenceId(record);
      GeneratedDocument document = new GeneratedDocument();
      document.setOrganizationId(organizationId);
      document.setAcademicYearId(academicYearId);
      document.setTemplateType(templateType);
      document.setFilename(templateType.toLowerCase(Locale.ROOT) + "_"
          + (referenceId == null ? UUID.randomUUID() : referenceId) + ".pdf");
      document.setStatus(GeneratedDocumentStatus.PROCESSING);
      document.setBulk(true);
      document.setLocked(true);
      document.setPublished(false);
      document.setBulkRequestId(bulkRequestId);
      document.setGeneratedBy(userId);
      document.setReferenceId(referenceId);
      document.setTemplateId(templateId);
      document.setRequestPayload(requestPayload);
      document.setDataJson(record);
      document.setCreatedAt(Instant.now());
      document.setUpdatedAt(Instant.now());
      documents.add(document);
    }
    return documents;
  }

  /** Renders one template record, persists its file, then stores a completed or failed status. */
  private void renderAndStoreDocument(
      GeneratedDocument document,
      Map<String, Object> record,
      String templateName,
      String bulkRequestId) {
    try {
      if (record.get("__providerError") != null) {
        throw new IllegalArgumentException(record.get("__providerError").toString());
      }
      byte[] pdf = render(templateName, record);
      String filename = UUID.randomUUID() + ".pdf";
      Path uploadRoot = Path.of("uploads").toAbsolutePath().normalize();
      Files.createDirectories(uploadRoot);
      Path destination = uploadRoot.resolve(filename).normalize();
      if (!destination.startsWith(uploadRoot)) throw new IllegalArgumentException("Invalid output path");
      Files.write(destination, pdf);
      document.setFilePath("/uploads/" + filename);
      document.setPublicUrl("/uploads/" + filename);
      document.setFileSize(Integer.toString(pdf.length));
      document.setStatus(GeneratedDocumentStatus.COMPLETED);
    } catch (Exception exception) {
      log.error(
          "Bulk PDF generation failed for request {} and document {}",
          bulkRequestId,
          document.getId(),
          exception);
      document.setStatus(GeneratedDocumentStatus.FAILED);
      document.setErrorMessage(exception.getMessage());
    }
    document.setUpdatedAt(Instant.now());
  }

  @Async
  public void processProviderJob(
      List<Integer> studentIds,
      Map<String, Object> config,
      String templateName,
      String templateType,
      Integer userId,
      Integer organizationId,
      Integer academicYearId,
      Integer templateId,
      String bulkRequestId) {
    List<Map<String, Object>> records = new ArrayList<>();
    for (Integer studentId : studentIds) {
      try {
        records.add(
            reportDataProviderService.generate(
                templateName, config, studentId, organizationId, academicYearId));
      } catch (Exception exception) {
        log.error(
            "Report data preparation failed for student {} in bulk request {}",
            studentId,
            bulkRequestId,
            exception);
        Map<String, Object> failed = new LinkedHashMap<>();
        failed.put("studentId", studentId);
        failed.put("__providerError", exception.getMessage());
        records.add(failed);
      }
    }
    Map<String, Object> requestPayload = new LinkedHashMap<>(config);
    requestPayload.put("standardId", config.get("standardId"));
    processRecords(
        records,
        templateName,
        templateType,
        userId,
        organizationId,
        academicYearId,
        bulkRequestId,
        templateId,
        requestPayload);
  }

  private Integer referenceId(Map<String, Object> record) {
    Integer value = parseInteger(record.get("studentId"));
    if (value == null && record.get("student") instanceof Map<?, ?> student)
      value = parseInteger(student.get("id"));
    if (value == null && record.get("student") instanceof Map<?, ?> student)
      value = parseInteger(student.get("studentId"));
    return value;
  }

  private byte[] render(String templateName, Map<String, Object> record) throws Exception {
    String source = templateResources.readHtml(templateName);
    Template compiled = handlebars.compileInline(source);
    return pdfComponent.generate(compiled.apply(record), Map.of());
  }

  private Integer parseInteger(Object value) {
    if (value instanceof Number n) return n.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (Exception ex) {
      return null;
    }
  }
}
