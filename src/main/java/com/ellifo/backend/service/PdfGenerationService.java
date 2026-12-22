package com.ellifo.backend.service;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.GeneratedDocument;
import com.ellifo.backend.entity.ReportCardConfiguration;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.DocTemplateRepository;
import com.ellifo.backend.repository.GeneratedDocumentRepository;
import com.ellifo.backend.repository.ReportCardConfigurationRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.Template;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PdfGenerationService {
  private final PdfComponent pdfComponent;
  private final StudentImportExportService studentService;
  private final StandardRepository standardRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final CurrentUserService currentUserService;
  private final OrganizationService organizationService;
  private final GeneratedDocumentRepository generatedDocumentRepository;
  private final ReportCardConfigurationRepository reportCardConfigurationRepository;
  private final PdfBulkAsyncService pdfBulkAsyncService;
  private final SubjectRepository subjectRepository;
  private final DocTemplateRepository docTemplateRepository;
  private final DocumentTemplateResourceService templateResources;
  private final ReportDataProviderService reportDataProviderService;
  private final Handlebars handlebars = new Handlebars();

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> generateClassIdCards(
      Integer userId, Map<String, Object> request) {
    User user = currentUserService.requireUser(userId);
    Integer organizationId = user.getOrganization() == null ? null : user.getOrganization().getId();
    Integer standardId = integer(request.get("standard_id"));
    if (standardId == null) {
      throw new ResponseStatusException(BAD_REQUEST, "standard_id is required");
    }
    var standard =
        standardRepository
            .findByIdAndOrganization_Id(standardId, organizationId)
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Standard not found"));
    List<Map<String, Object>> students =
        studentService.studentsByStandard(organizationId, standardId, null);
    Integer selectedStudentId = integer(request.get("student_id"));
    if (selectedStudentId != null) {
      students =
          students.stream()
              .filter(student -> selectedStudentId.equals(integer(student.get("id"))))
              .toList();
    }
    if (students.isEmpty()) {
      throw new ResponseStatusException(BAD_REQUEST, "No students found in this class");
    }

    String templateName = text(request.get("template_name"));
    byte[] pdf = generatePdf(user, standard, students, templateName);
    return pdfResponse(pdf, students.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> generateSingleIdCard(
      Integer userId, Map<String, Object> request) {
    User user = currentUserService.requireUser(userId);
    Integer organizationId = user.getOrganization() == null ? null : user.getOrganization().getId();
    Integer studentId = integer(request.get("studentId"));
    String templateType = text(request.get("templateType"));
    Integer templateId = integer(request.get("templateId"));
    Integer standardId = integer(firstValue(request, "standardId", "standard_id"));
    if (studentId == null) throw new ResponseStatusException(BAD_REQUEST, "studentId is required");

    if ("REPORT_CARD".equalsIgnoreCase(templateType)) {
      return generateSingleReportCard(
          userId, organizationId, studentId, standardId, templateId, request);
    }
    if (!"ID_CARD".equalsIgnoreCase(templateType)) {
      throw new ResponseStatusException(BAD_REQUEST, "Unsupported templateType");
    }

    var mapping =
        studentStandardRepository
            .findAllByStudent_IdAndOrganization_IdOrderByIdDesc(studentId, organizationId)
            .stream()
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Student class not found"));
    var standard = mapping.getStandard();
    List<Map<String, Object>> students =
        studentService
            .studentsByStandard(organizationId, standard.getId(), mapping.getAcademicYear().getId())
            .stream()
            .filter(student -> studentId.equals(integer(student.get("id"))))
            .toList();
    byte[] pdf = generatePdf(user, standard, students, text(request.get("templateName")));
    return pdfResponse(pdf, students.size());
  }

  private ApiResponseDto<Map<String, Object>> generateSingleReportCard(
      Integer userId,
      Integer organizationId,
      Integer studentId,
      Integer standardId,
      Integer templateId,
      Map<String, Object> request) {
    if (templateId == null || standardId == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateId and standardId are required");
    Integer yearId = organizationService.currentAcademicYearId(organizationId);
    var template =
        docTemplateRepository
            .findById(templateId)
            .filter(t -> t.getOrganizationId() == null || organizationId.equals(t.getOrganizationId()))
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    ReportCardConfiguration saved =
        reportCardConfigurationRepository
            .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
                organizationId, yearId, templateId, standardId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT,
                        "Save the report card configuration before generating reports"));
    List<GeneratedDocument> existing =
        generatedDocumentRepository
            .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(
                organizationId, yearId, templateId)
            .stream()
            .filter(d -> "REPORT_CARD".equals(d.getTemplateType()))
            .filter(d -> Objects.equals(d.getReferenceId(), studentId))
            .filter(
                d ->
                    Objects.equals(
                        integer(objectMap(d.getRequestPayload()).get("standardId")),
                        standardId))
            .toList();
    if (existing.stream().anyMatch(d -> Boolean.TRUE.equals(d.getPublished())))
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish this student report before regenerating it");

    Map<String, Object> config = new LinkedHashMap<>(saved.getConfigData() == null ? Map.of() : saved.getConfigData());
    Map<String, Object> submittedConfig = objectMap(request.get("config"));
    config.putAll(submittedConfig);
    config.putAll(request);
    config.put("standardId", standardId);
    String templateKey =
        resolveProviderTemplate(
            firstValue(request, "templateName", "template_name"),
            template.getTitle(),
            template.getDisplayName(),
            "REPORT_CARD");
    Map<String, Object> data =
        reportDataProviderService.generate(templateKey, config, studentId, organizationId, yearId);
    try {
      String source = templateResources.readHtml(templateKey);
      byte[] pdf = pdfComponent.generate(handlebars.compileInline(source).apply(data), Map.of());
      String filename = UUID.randomUUID() + ".pdf";
      java.nio.file.Path root = java.nio.file.Path.of("uploads").toAbsolutePath().normalize();
      java.nio.file.Files.createDirectories(root);
      java.nio.file.Path destination = root.resolve(filename).normalize();
      java.nio.file.Files.write(destination, pdf);
      GeneratedDocument document = existing.stream().findFirst().orElseGet(GeneratedDocument::new);
      Instant now = Instant.now();
      document.setOrganizationId(organizationId);
      document.setAcademicYearId(yearId);
      document.setTemplateId(templateId);
      document.setTemplateType("REPORT_CARD");
      document.setReferenceId(studentId);
      document.setFilename(text(request.get("filename")) == null ? filename : text(request.get("filename")));
      document.setFilePath("/uploads/" + filename);
      document.setPublicUrl("/uploads/" + filename);
      document.setFileSize(Integer.toString(pdf.length));
      document.setStatus("COMPLETED");
      document.setGeneratedBy(userId);
      document.setDataJson(data);
      document.setRequestPayload(new LinkedHashMap<>(request));
      document.setLocked(true);
      document.setPublished(false);
      document.setBulk(false);
      if (document.getCreatedAt() == null) document.setCreatedAt(now);
      document.setUpdatedAt(now);
      Map<String, Object> response = mapDocument(generatedDocumentRepository.save(document));
      return ApiResponseDto.success("Single report card PDF generated successfully", response);
    } catch (IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not render report card PDF");
    }
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> documents() {
    List<Map<String, Object>> rows =
        generatedDocumentRepository
            .findAllByOrganizationIdOrderByCreatedAtDesc(currentUserService.organizationId())
            .stream()
            .map(this::mapDocument)
            .toList();
    return ApiResponseDto.success("PDF generations fetched for organization", rows)
        .withExtra("count", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> documentsByType(String type) {
    List<Map<String, Object>> rows =
        generatedDocumentRepository
            .findAllByOrganizationIdAndTemplateTypeOrderByCreatedAtDesc(
                currentUserService.organizationId(), type)
            .stream()
            .map(this::mapDocument)
            .toList();
    return ApiResponseDto.success("PDF generations fetched by type", rows)
        .withExtra("count", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> statistics() {
    Integer orgId = currentUserService.organizationId();
    Map<String, Object> stats = new LinkedHashMap<>();
    stats.put("total", generatedDocumentRepository.countByOrganizationId(orgId));
    stats.put(
        "completed",
        generatedDocumentRepository.countByOrganizationIdAndStatus(orgId, "COMPLETED"));
    stats.put(
        "pending",
        generatedDocumentRepository.countByOrganizationIdAndStatusIn(
            orgId, List.of("PENDING", "PROCESSING")));
    stats.put(
        "failed", generatedDocumentRepository.countByOrganizationIdAndStatus(orgId, "FAILED"));
    return ApiResponseDto.success("PDF generation statistics retrieved", stats);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> bulkStatus(String bulkRequestId) {
    List<Map<String, Object>> rows =
        generatedDocumentRepository
            .findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
                currentUserService.organizationId(), bulkRequestId)
            .stream()
            .map(this::mapDocument)
            .toList();
    if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Bulk request not found");
    long complete = rows.stream().filter(row -> "COMPLETED".equals(row.get("status"))).count();
    long failed = rows.stream().filter(row -> "FAILED".equals(row.get("status"))).count();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("bulkRequestId", bulkRequestId);
    data.put("total", rows.size());
    data.put("completed", complete);
    data.put("failed", failed);
    data.put(
        "status",
        complete + failed == rows.size() ? (failed == 0 ? "COMPLETED" : "FAILED") : "PROCESSING");
    data.put("documents", rows);
    return ApiResponseDto.success("Bulk status retrieved", data);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> toggleLock(Map<String, Object> input) {
    Integer orgId = currentUserService.organizationId();
    Boolean locked = input.get("is_locked") instanceof Boolean value ? value : null;
    if (locked == null) throw new ResponseStatusException(BAD_REQUEST, "is_locked is required");
    Integer id = integer(input.get("id"));
    String bulkId = text(input.get("bulkRequestId"));
    Object idsRaw = input.get("ids");
    List<GeneratedDocument> documents;
    if (id != null)
      documents =
          generatedDocumentRepository
              .findByIdAndOrganizationId(id, orgId)
              .map(List::of)
              .orElse(List.of());
    else if (bulkId != null)
      documents =
          generatedDocumentRepository.findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
              orgId, bulkId);
    else if (idsRaw instanceof List<?> ids && !ids.isEmpty()) {
      List<Integer> values =
          ids.stream().map(this::integer).filter(java.util.Objects::nonNull).toList();
      if (values.isEmpty())
        throw new ResponseStatusException(BAD_REQUEST, "ids must contain document ids");
      documents =
          generatedDocumentRepository.findAllByOrganizationIdOrderByCreatedAtDesc(orgId).stream()
              .filter(d -> values.contains(d.getId()))
              .toList();
    } else throw new ResponseStatusException(BAD_REQUEST, "id, ids, or bulkRequestId is required");
    documents.forEach(
        document -> {
          document.setLocked(locked);
          document.setUpdatedAt(Instant.now());
        });
    generatedDocumentRepository.saveAll(documents);
    int updated = documents.size();
    return ApiResponseDto.success(
        "Document lock status updated", Map.of("is_locked", locked, "updated_count", updated));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> deleteDocument(Integer id) {
    GeneratedDocument document =
        generatedDocumentRepository
            .findByIdAndOrganizationId(id, currentUserService.organizationId())
            .orElseThrow(
                () -> new ResponseStatusException(NOT_FOUND, "PDF generation record not found"));
    if (Boolean.TRUE.equals(document.getPublished()))
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT, "Unpublish this report before deleting it");
    generatedDocumentRepository.delete(document);
    return ApiResponseDto.success("PDF generation record deleted successfully", Map.of("id", id));
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> deleteBulk(Map<String, Object> input) {
    Object raw = input.get("ids");
    if (!(raw instanceof List<?> values) || values.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "ids must be a non-empty array");
    List<Integer> ids =
        values.stream().map(this::integer).filter(java.util.Objects::nonNull).toList();
    if (ids.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "ids must contain document ids");
    int deleted =
        generatedDocumentRepository.deleteByOrganizationIdAndIdInAndPublishedFalse(
            currentUserService.organizationId(), ids);
    return ApiResponseDto.success(
        "PDF generation records deleted", Map.of("deleted_count", deleted));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> reportCardConfigs() {
    List<Map<String, Object>> rows =
        reportCardConfigurationRepository
            .findAllByOrganizationIdAndAcademicYearIdOrderByUpdatedAtDesc(
                currentUserService.organizationId(),
                organizationService.currentAcademicYearId(currentUserService.organizationId()))
            .stream()
            .map(this::mapConfig)
            .toList();
    return ApiResponseDto.success("Report card configurations retrieved", rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> reportCardConfig(
      Integer templateId, Integer standardId) {
    Map<String, Object> row =
        reportCardConfigurationRepository
            .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
                currentUserService.organizationId(),
                organizationService.currentAcademicYearId(currentUserService.organizationId()),
                templateId,
                standardId)
            .map(this::mapConfig)
            .orElse(null);
    return ApiResponseDto.success("Report card configuration retrieved", row);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> saveReportCardConfig(Map<String, Object> input) {
    Integer templateId = integer(input.get("templateId")),
        standardId = integer(input.get("standardId"));
    if (templateId == null
        || standardId == null
        || !(input.get("config") instanceof Map<?, ?> config))
      throw new ResponseStatusException(
          BAD_REQUEST, "templateId, standardId, and config are required");
    Integer orgId = currentUserService.organizationId(),
        yearId = organizationService.currentAcademicYearId(currentUserService.organizationId());
    ReportCardConfiguration savedConfig =
        reportCardConfigurationRepository
            .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
                orgId, yearId, templateId, standardId)
            .orElseGet(ReportCardConfiguration::new);
    if (savedConfig.getId() != null && savedConfig.isPublished())
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish the report cards before editing configuration");
    Map<String, Object> values = new LinkedHashMap<>();
    config.forEach((k, v) -> values.put(String.valueOf(k), v));
    Instant now = Instant.now();
    savedConfig.setOrganizationId(orgId);
    savedConfig.setAcademicYearId(yearId);
    savedConfig.setTemplateId(templateId);
    savedConfig.setStandardId(standardId);
    savedConfig.setConfigData(values);
    savedConfig.setUpdatedBy(currentUserService.userId());
    savedConfig.setUpdatedAt(now);
    if (savedConfig.getId() == null) {
      savedConfig.setCreatedBy(currentUserService.userId());
      savedConfig.setCreatedAt(now);
    }
    reportCardConfigurationRepository.save(savedConfig);
    return reportCardConfig(templateId, standardId);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> reportCardStudents(
      Integer templateId, Integer standardId) {
    Integer orgId = currentUserService.organizationId();
    Integer yearId = organizationService.currentAcademicYearId(orgId);
    List<Map<String, Object>> students =
        studentService.studentsByStandard(orgId, standardId, yearId);
    List<Map<String, Object>> documents =
        generatedDocumentRepository
            .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(orgId, yearId, templateId)
            .stream()
            .filter(
                d ->
                    "REPORT_CARD".equals(d.getTemplateType())
                        && Objects.equals(
                            integer(objectMap(d.getRequestPayload()).get("standardId")),
                            standardId))
            .sorted(
                java.util.Comparator.comparing(
                    GeneratedDocument::getUpdatedAt,
                    java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
            .map(this::mapDocument)
            .toList();
    Map<Integer, Map<String, Object>> byStudent = new LinkedHashMap<>();
    for (Map<String, Object> doc : documents) {
      Object rawId = doc.get("reference_id");
      if (rawId instanceof Number number) byStudent.putIfAbsent(number.intValue(), doc);
    }
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> student : students) {
      Integer studentId = integer(student.get("id"));
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("studentId", studentId);
      item.put(
          "studentName",
          join(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
      Map<String, Object> doc = byStudent.get(studentId);
      item.put("success", doc != null && "COMPLETED".equals(doc.get("status")));
      item.put("status", doc == null ? "NOT_GENERATED" : doc.get("status"));
      item.put("isPublished", doc != null && Boolean.TRUE.equals(doc.get("is_published")));
      item.put("isLocked", doc == null || Boolean.TRUE.equals(doc.get("is_locked")));
      item.put("id", doc == null ? null : doc.get("id"));
      item.put("public_url", doc == null ? null : doc.get("public_url"));
      result.add(item);
    }
    return ApiResponseDto.success("Report card students retrieved", result);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> publishReportCards(Map<String, Object> input) {
    Integer templateId = integer(input.get("templateId")),
        standardId = integer(input.get("standardId"));
    Integer studentId = integer(input.get("studentId"));
    boolean published = Boolean.TRUE.equals(input.get("published"));
    if (templateId == null || standardId == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateId and standardId are required");
    Integer orgId = currentUserService.organizationId();
    Integer yearId = organizationService.currentAcademicYearId(orgId);
    List<GeneratedDocument> docs =
        generatedDocumentRepository
            .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(orgId, yearId, templateId)
            .stream()
            .filter(
                d ->
                    "REPORT_CARD".equals(d.getTemplateType())
                        && Objects.equals(
                            integer(objectMap(d.getRequestPayload()).get("standardId")),
                            standardId))
            .filter(d -> studentId == null || Objects.equals(d.getReferenceId(), studentId))
            .toList();
    if (published) {
      if (docs.stream().anyMatch(d -> !"COMPLETED".equals(d.getStatus())))
        throw new ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT,
            "Only completed reports can be published");
    }
    docs.forEach(
        d -> {
          d.setPublished(published);
          d.setUpdatedAt(Instant.now());
        });
    generatedDocumentRepository.saveAll(docs);
    reportCardConfigurationRepository
        .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
            orgId, yearId, templateId, standardId)
        .ifPresent(
            c -> {
              c.setPublished(published);
              c.setUpdatedAt(Instant.now());
              reportCardConfigurationRepository.save(c);
            });
    int count = docs.size();
    return ApiResponseDto.success(
        "Report card publish state updated", Map.of("count", count, "published", published));
  }

  @Transactional(readOnly = true)
  public byte[] downloadCombinedReportCards(Integer templateId, Integer standardId) {
    if (templateId == null || standardId == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateId and standardId are required");
    Integer orgId = currentUserService.organizationId();
    Integer yearId = organizationService.currentAcademicYearId(orgId);
    List<GeneratedDocument> documents =
        generatedDocumentRepository
            .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(orgId, yearId, templateId)
            .stream()
            .filter(
                d -> "REPORT_CARD".equals(d.getTemplateType()) && "COMPLETED".equals(d.getStatus()))
            .filter(
                d ->
                    Objects.equals(
                        integer(objectMap(d.getRequestPayload()).get("standardId")),
                        standardId))
            .sorted(
                java.util.Comparator.comparing(
                    GeneratedDocument::getUpdatedAt,
                    java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
            .collect(
                java.util.stream.Collectors.toMap(
                    GeneratedDocument::getReferenceId,
                    d -> d,
                    (older, newer) -> newer,
                    java.util.TreeMap::new))
            .values()
            .stream()
            .toList();
    return mergeDocuments(
        documents,
        "No generated report cards are available to combine",
        "No readable report PDFs are available");
  }

  @Transactional(readOnly = true)
  public byte[] downloadCombinedStudentDocuments(
      String templateType, Integer templateId, List<Integer> studentIds) {
    String type = templateType == null ? "" : templateType.toUpperCase(java.util.Locale.ROOT);
    if (!List.of("ID_CARD", "LC", "BF", "CERTIFICATE").contains(type)
        || studentIds == null
        || studentIds.isEmpty()
        || ("CERTIFICATE".equals(type) && templateId == null))
      throw new ResponseStatusException(
          BAD_REQUEST, "supported templateType and studentIds are required");
    Integer orgId = currentUserService.organizationId();
    Integer yearId = organizationService.currentAcademicYearId(orgId);
    Map<Integer, GeneratedDocument> docs =
        generatedDocumentRepository.findAllByOrganizationIdOrderByCreatedAtDesc(orgId).stream()
            .filter(d -> type.equals(d.getTemplateType()) && "COMPLETED".equals(d.getStatus()))
            .filter(
                d ->
                    !List.of("ID_CARD", "BF", "CERTIFICATE").contains(type)
                        || Objects.equals(d.getAcademicYearId(), yearId))
            .filter(
                d -> !"CERTIFICATE".equals(type) || Objects.equals(d.getTemplateId(), templateId))
            .filter(d -> studentIds.contains(d.getReferenceId()))
            .collect(
                java.util.stream.Collectors.toMap(
                    GeneratedDocument::getReferenceId, d -> d, (older, newer) -> newer));
    List<GeneratedDocument> selected =
        studentIds.stream().map(docs::get).filter(Objects::nonNull).toList();
    return mergeDocuments(
        selected,
        "No generated documents are available to combine",
        "No readable student PDFs are available");
  }

  private byte[] mergeDocuments(
      List<GeneratedDocument> documents, String noneMessage, String unreadableMessage) {
    if (documents.isEmpty()) throw new ResponseStatusException(NOT_FOUND, noneMessage);
    try (var output = new java.io.ByteArrayOutputStream()) {
      PDFMergerUtility merger = new PDFMergerUtility();
      merger.setDestinationStream(output);
      int added = 0;
      for (GeneratedDocument document : documents) {
        String key = text(document.getPublicUrl());
        if (key.isBlank()) key = text(document.getFilePath());
        if (key.isBlank()) key = text(document.getFilename());
        if (key.isBlank()) continue;
        merger.addSource(new RandomAccessReadBuffer(decodeOrLoad(key)));
        added++;
      }
      if (added == 0) throw new ResponseStatusException(NOT_FOUND, unreadableMessage);
      merger.mergeDocuments(IOUtils.createMemoryOnlyStreamCache());
      return output.toByteArray();
    } catch (ResponseStatusException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
          "Could not combine generated PDFs");
    }
  }

  @Transactional(readOnly = true)
  public byte[] downloadSingle(Map<String, Object> input) {
    String key = text(input.get("key"));
    if (key == null) throw new ResponseStatusException(BAD_REQUEST, "key is required");
    return decodeOrLoad(key);
  }

  @Transactional(readOnly = true)
  public byte[] downloadBulk(Map<String, Object> input) {
    String bulkId = text(input.get("bulkRequestId"));
    if (bulkId == null) throw new ResponseStatusException(BAD_REQUEST, "bulkRequestId is required");
    List<Map<String, Object>> docs =
        generatedDocumentRepository
            .findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
                currentUserService.organizationId(), bulkId)
            .stream()
            .filter(d -> "COMPLETED".equals(d.getStatus()))
            .map(this::mapDocument)
            .toList();
    if (docs.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Bulk documents not found");
    try (var output = new java.io.ByteArrayOutputStream();
        var zip = new java.util.zip.ZipOutputStream(output)) {
      for (Map<String, Object> doc : docs) {
        String key = text(doc.get("public_url"));
        if (key == null) key = text(doc.get("file_path"));
        if (key == null) continue;
        zip.putNextEntry(
            new java.util.zip.ZipEntry(
                text(doc.get("filename")) == null
                    ? UUID.randomUUID() + ".pdf"
                    : text(doc.get("filename"))));
        zip.write(decodeOrLoad(key));
        zip.closeEntry();
      }
      zip.finish();
      return output.toByteArray();
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
          "Could not prepare bulk download");
    }
  }

  public byte[] generateHtml(String html) {
    if (html == null || html.isBlank())
      throw new ResponseStatusException(BAD_REQUEST, "html is required");
    return pdfComponent.generate(html, Map.of());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> generateTemplate(Map<String, Object> request) {
    String templateName = text(request.get("templateName"));
    Object rawData = request.get("data");
    if (templateName == null || !(rawData instanceof Map<?, ?> rawMap))
      throw new ResponseStatusException(BAD_REQUEST, "templateName and data are required");
    String relative = templateName.replace('\\', '/');
    if (relative.startsWith("/") || relative.contains(".."))
      throw new ResponseStatusException(BAD_REQUEST, "Invalid template name");
    try {
      String source = templateResources.readHtml(relative);
      Map<String, Object> data = new LinkedHashMap<>();
      rawMap.forEach((key, value) -> data.put(String.valueOf(key), value));
      Template compiled = handlebars.compileInline(source);
      byte[] pdf = pdfComponent.generate(compiled.apply(data), Map.of());
      String dataUrl = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdf);
      Map<String, Object> output = new LinkedHashMap<>();
      output.put("public_url", dataUrl);
      output.put("file_path", dataUrl);
      output.put(
          "filename",
          text(request.get("filename")) == null
              ? "generated_document.pdf"
              : text(request.get("filename")));
      return ApiResponseDto.success("PDF generated successfully", output);
    } catch (IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
          "Could not render PDF template");
    }
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> startProviderBulk(
      Integer userId, Map<String, Object> request) {
    Integer templateId = integer(request.get("templateId"));
    if (templateId == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateId is required");
    Integer orgId = currentUserService.organizationId(),
        yearId = organizationService.currentAcademicYearId(orgId);
    var template =
        docTemplateRepository
            .findById(templateId)
            .filter(t -> t.getOrganizationId() == null || orgId.equals(t.getOrganizationId()))
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    if (takesExcelMarks(template))
      throw new ResponseStatusException(
          BAD_REQUEST,
          "This report card takes marks from an Excel sheet. Upload the filled sheet to generate"
              + " it.");
    Map<String, Object> bodyConfig = objectMap(request.get("config"));
    Map<String, Object> finalConfig = new LinkedHashMap<>(bodyConfig);
    finalConfig.putAll(request);
    Integer standardId =
        integer(firstValue(finalConfig, "standardId", "standard_id", "classId", "class_id"));
    if (standardId == null)
      throw new ResponseStatusException(BAD_REQUEST, "standardId is required");
    standardRepository
        .findByIdAndOrganization_Id(standardId, orgId)
        .filter(
            s -> s.getAcademicYear() != null && Objects.equals(s.getAcademicYear().getId(), yearId))
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    NOT_FOUND, "Class not found in the current academic year"));
    String type = text(request.get("templateType"));
    if (type == null) type = template.getType();
    ReportCardConfiguration saved =
        reportCardConfigurationRepository
            .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
                orgId, yearId, templateId, standardId)
            .orElse(null);
    if (saved != null && saved.isPublished())
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish the class reports before generating them again");
    if (saved == null && "REPORT_CARD".equalsIgnoreCase(type))
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Save the report card configuration before generating reports");
    if (saved != null && saved.getConfigData() != null) {
      finalConfig = new LinkedHashMap<>(saved.getConfigData());
      finalConfig.put("templateId", templateId);
      finalConfig.put("standardId", standardId);
    }
    String templateKey =
        resolveProviderTemplate(
            request.get("templateName"), template.getTitle(), template.getDisplayName(), type);
    List<Integer> studentIds =
        studentService.studentsByStandard(orgId, standardId, yearId).stream()
            .map(row -> integer(row.get("id")))
            .filter(Objects::nonNull)
            .toList();
    if (studentIds.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "No students found for processing");
    String bulk = text(request.get("bulkRequestId"));
    if (bulk == null) bulk = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    pdfBulkAsyncService.processProviderJob(
        studentIds, finalConfig, templateKey, type, userId, orgId, yearId, templateId, bulk);
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("bulkRequestId", bulk);
    response.put("totalStudents", studentIds.size());
    response.put("message", "Process started. You can track progress via status endpoint.");
    return ApiResponseDto.success("Bulk PDF generation started", response);
  }

  private boolean takesExcelMarks(com.ellifo.backend.entity.DocTemplate template) {
    Object raw = template.getSchemaData() == null ? null : template.getSchemaData().get("config");
    if (!(raw instanceof Map<?, ?> fields)) return false;
    return fields.values().stream()
        .anyMatch(
            value ->
                value instanceof Map<?, ?> field
                    && "excel".equalsIgnoreCase(String.valueOf(field.get("type"))));
  }

  private String resolveProviderTemplate(
      Object requested, String title, String displayName, String type) {
    String cleanType = type == null ? "" : type.toUpperCase(java.util.Locale.ROOT);
    List<String> folders =
        switch (cleanType) {
          case "REPORT_CARD" -> List.of("report-cards", "report_card");
          case "ID_CARD" -> List.of("id_card");
          case "LC" -> List.of("lc", "LC");
          case "BF" -> List.of("BF", "bf");
          case "CERTIFICATE" -> List.of("certificate", "certificates");
          default -> List.of(cleanType.toLowerCase(java.util.Locale.ROOT));
        };
    List<String> candidates = new ArrayList<>();
    if (requested != null) candidates.add(requested.toString());
    for (String name :
        List.of(title == null ? "" : title, displayName == null ? "" : displayName)) {
      if (name.isBlank()) continue;
      String base = name.replaceFirst("(?i)\\.html$", "");
      candidates.add(name);
      candidates.add(base);
      if (!base.contains("/")) for (String folder : folders) candidates.add(folder + "/" + base);
    }
    for (String candidate : new java.util.LinkedHashSet<>(candidates)) {
      String relative = candidate.replace('\\', '/').replaceFirst("(?i)\\.html$", "");
      if (relative.startsWith("/") || relative.contains("..")) continue;
      if (!templateResources.exists(relative)) continue;
      String key = relative.toLowerCase(java.util.Locale.ROOT);
      boolean known =
          key.contains("report-cards/")
              || key.contains("report_card/")
              || key.startsWith("student")
              || key.startsWith("id_card/")
              || key.startsWith("lc/")
              || key.startsWith("bf/")
              || key.startsWith("certificate/");
      if (known) return relative;
    }
    throw new ResponseStatusException(
        BAD_REQUEST, "No generator found for template \"" + title + "\"");
  }

  private Object firstValue(Map<String, Object> map, String... keys) {
    for (String key : keys) if (map.get(key) != null) return map.get(key);
    return null;
  }

  private Map<String, Object> objectMap(Object value) {
    value = jsonObject(value);
    if (!(value instanceof Map<?, ?> map)) return Map.of();
    Map<String, Object> result = new LinkedHashMap<>();
    map.forEach((k, v) -> result.put(String.valueOf(k), v));
    return result;
  }

  private Object jsonObject(Object value) {
    if (value instanceof com.fasterxml.jackson.databind.JsonNode node) {
      if (node.isTextual()) return jsonObject(node.textValue());
      return new com.fasterxml.jackson.databind.ObjectMapper().convertValue(node, Object.class);
    }
    if (!(value instanceof String json)) return value;
    try {
      return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, Object.class);
    } catch (com.fasterxml.jackson.core.JsonProcessingException ignored) {
      return value;
    }
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> startTemplateWiseBulk(
      Integer userId, byte[] fileBytes, String templateName, String templateType) {
    if (fileBytes == null || fileBytes.length == 0)
      throw new ResponseStatusException(BAD_REQUEST, "File is required");
    if (templateName == null
        || templateName.isBlank()
        || templateType == null
        || templateType.isBlank())
      throw new ResponseStatusException(BAD_REQUEST, "templateName and templateType are required");
    List<Map<String, Object>> records;
    try (Workbook workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(fileBytes))) {
      String type = templateType.toLowerCase(java.util.Locale.ROOT);
      records = type.contains("preschool") ? preschoolRecords(workbook) : classXiRecords(workbook);
    } catch (Exception exception) {
      throw new ResponseStatusException(
          BAD_REQUEST, "Excel parsing failed: " + exception.getMessage());
    }
    if (records.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "No student rows found in the Excel file");
    User user = currentUserService.requireUser(userId);
    Integer orgId = user.getOrganization() == null ? null : user.getOrganization().getId();
    if (orgId == null) throw new ResponseStatusException(NOT_FOUND, "Organization not found");
    String bulkRequestId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    pdfBulkAsyncService.processRecords(
        records,
        templateName,
        templateType,
        userId,
        orgId,
        organizationService.currentAcademicYearId(orgId),
        bulkRequestId);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("rows", records.size());
    data.put("bulkRequestId", bulkRequestId);
    data.put("message", "PDF generation started. Track progress using the bulk status endpoint.");
    return ApiResponseDto.success("PDF generation started", data);
  }

  @Transactional(readOnly = true)
  public byte[] downloadMarksSheet(Integer standardId) {
    Integer orgId = currentUserService.organizationId();
    var standard =
        standardRepository
            .findByIdAndOrganization_Id(standardId, orgId)
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Class not found"));
    Integer yearId = organizationService.currentAcademicYearId(orgId);
    List<Map<String, Object>> students =
        studentService.studentsByStandard(orgId, standardId, yearId);
    if (students.isEmpty())
      throw new ResponseStatusException(
          BAD_REQUEST, "This class has no students in the current academic year");
    List<String> subjects =
        subjectRepository
            .findAllByOrganization_IdAndStandard_IdAndActiveTrueOrderByIdAsc(orgId, standardId)
            .stream()
            .map(com.ellifo.backend.entity.Subject::getName)
            .toList();
    if (subjects.isEmpty()) subjects = List.of("Subject 1", "Subject 2", "Subject 3");
    try (Workbook workbook = new XSSFWorkbook();
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
      Sheet marks = workbook.createSheet("Marks");
      marks.createFreezePane(3, 2);
      Row header = marks.createRow(0);
      int col = 0;
      for (String title : List.of("Student ID", "Roll No", "Student Name"))
        header.createCell(col++).setCellValue(title);
      for (String subject : subjects) header.createCell(col++).setCellValue(subject);
      header.createCell(col++).setCellValue("Attendance");
      header.createCell(col).setCellValue("Rank");
      Row max = marks.createRow(1);
      max.createCell(0).setCellValue("MAX");
      max.createCell(2).setCellValue("Maximum marks →");
      for (int i = 0; i < subjects.size(); i++) max.createCell(i + 3).setCellValue(100);
      for (int i = 0; i < students.size(); i++) {
        Map<String, Object> student = students.get(i);
        Row row = marks.createRow(i + 2);
        row.createCell(0).setCellValue(String.valueOf(student.get("id")));
        row.createCell(1).setCellValue(text(student.get("roll_number")));
        row.createCell(2)
            .setCellValue(
                join(
                    student.get("first_name"),
                    student.get("middle_name"),
                    student.get("last_name")));
      }
      Sheet details = workbook.createSheet("Details");
      details.createRow(0).createCell(0).setCellValue("Term / exam name");
      details.getRow(0).createCell(1).setCellValue("Term 1");
      details.createRow(1).createCell(0).setCellValue("Academic year");
      details
          .getRow(1)
          .createCell(1)
          .setCellValue(
              standard.getAcademicYear() == null ? "" : standard.getAcademicYear().getName());
      for (int i = 0; i < 3 + subjects.size() + 2; i++) marks.autoSizeColumn(i);
      workbook.write(output);
      return output.toByteArray();
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
          "Could not create the marks sheet");
    }
  }

  private List<Map<String, Object>> preschoolRecords(Workbook workbook) {
    Sheet sheet = workbook.getSheetAt(0);
    if (sheet == null) return List.of();
    DataFormatter formatter = new DataFormatter();
    Row header = sheet.getRow(0);
    if (header == null) throw new IllegalArgumentException("Header row is missing");
    Map<String, Integer> columns = headers(header, formatter);
    if (!columns.containsKey("studentid") || !columns.containsKey("name"))
      throw new IllegalArgumentException("Required columns studentId and name are missing");
    List<Map<String, Object>> records = new ArrayList<>();
    for (int i = 1; i <= sheet.getLastRowNum(); i++) {
      Row row = sheet.getRow(i);
      if (row == null) continue;
      String sid = cell(row, columns.get("studentid"), formatter);
      if (sid.isBlank()) continue;
      Map<String, Object> student = new LinkedHashMap<>();
      student.put("studentId", sid);
      student.put("name", cell(row, columns.get("name"), formatter));
      student.put("section", cell(row, columns.get("section"), formatter));
      student.put("rollNumber", cell(row, columns.get("rollnumber"), formatter));
      Map<String, Object> grades = new LinkedHashMap<>(), skills = new LinkedHashMap<>();
      for (String key :
          List.of("language", "mathematics", "science", "socialStudies", "art", "physical"))
        grades.put(key, cell(row, columns.get(key.toLowerCase(java.util.Locale.ROOT)), formatter));
      for (String key : List.of("participation", "creativity", "cooperation", "discipline"))
        skills.put(key, cell(row, columns.get(key), formatter));
      Map<String, Object> record = new LinkedHashMap<>();
      record.put("student", student);
      record.put("grades", grades);
      record.put("skills", skills);
      record.put("remarks", cell(row, columns.get("remarks"), formatter));
      records.add(record);
    }
    return records;
  }

  private List<Map<String, Object>> classXiRecords(Workbook workbook) {
    Sheet sheet =
        workbook.getNumberOfSheets() > 1 ? workbook.getSheetAt(1) : workbook.getSheetAt(0);
    if (sheet == null) return List.of();
    DataFormatter formatter = new DataFormatter();
    Row subjectsRow = sheet.getRow(0), fieldsRow = sheet.getRow(1);
    if (subjectsRow == null || fieldsRow == null)
      throw new IllegalArgumentException(
          "Class XI workbook requires subject and field header rows");
    int width = Math.max(subjectsRow.getLastCellNum(), fieldsRow.getLastCellNum());
    int idCol = -1;
    List<String> subjects = new ArrayList<>(), fields = new ArrayList<>();
    String current = "";
    for (int c = 0; c < width; c++) {
      String subject = cell(subjectsRow, c, formatter), field = cell(fieldsRow, c, formatter);
      if (!subject.isBlank()) current = subject;
      subjects.add(current);
      fields.add(field);
      if ("studentid".equalsIgnoreCase(field)) idCol = c;
    }
    if (idCol < 0)
      throw new IllegalArgumentException("studentId column not found in field header row");
    List<Map<String, Object>> records = new ArrayList<>();
    for (int r = 2; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null) continue;
      String sid = cell(row, idCol, formatter);
      if (sid.isBlank()) continue;
      Map<String, Object> student = Map.of("studentId", sid);
      Map<String, Map<String, Object>> bySubject = new LinkedHashMap<>();
      for (int c = 0; c < width; c++) {
        if (c == idCol || fields.get(c).isBlank() || subjects.get(c).isBlank()) continue;
        String value = cell(row, c, formatter);
        if (value.isBlank()) continue;
        bySubject
            .computeIfAbsent(subjects.get(c), k -> new LinkedHashMap<>())
            .put(fields.get(c), value);
      }
      List<Map<String, Object>> subjectList = new ArrayList<>();
      bySubject.forEach(
          (name, marks) -> {
            marks.put("name", name);
            subjectList.add(marks);
          });
      Map<String, Object> record = new LinkedHashMap<>();
      record.put("student", student);
      record.put("subjects", subjectList);
      record.put("activities", List.of());
      records.add(record);
    }
    return records;
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> startReportCardExcelBulk(
      Integer userId,
      byte[] fileBytes,
      Integer templateId,
      String templateType,
      Integer standardId,
      Map<String, Object> staff) {
    if (fileBytes == null || fileBytes.length == 0 || templateId == null || standardId == null)
      throw new ResponseStatusException(
          BAD_REQUEST, "Upload the filled marks sheet and provide templateId and standardId");
    Integer orgId = currentUserService.organizationId(),
        yearId = organizationService.currentAcademicYearId(orgId);
    var template =
        docTemplateRepository
            .findById(templateId)
            .filter(t -> t.getOrganizationId() == null || orgId.equals(t.getOrganizationId()))
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    ReportCardConfiguration config =
        reportCardConfigurationRepository
            .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
                orgId, yearId, templateId, standardId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT,
                        "Save the report card configuration before generating reports"));
    if (config.isPublished())
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish class reports before generating them again");
    List<Map<String, Object>> records;
    int skipped;
    try (Workbook workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(fileBytes))) {
      ExcelMarks parsed = parseMarksWorkbook(workbook, orgId, yearId, standardId);
      records = parsed.records();
      skipped = parsed.skipped();
    } catch (ResponseStatusException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new ResponseStatusException(
          BAD_REQUEST, "Could not read the report card marks sheet: " + exception.getMessage());
    }
    if (records.isEmpty())
      throw new ResponseStatusException(
          BAD_REQUEST, "No marks found. Fill in marks for at least one student.");
    String title = template.getTitle();
    if (title == null || title.isBlank())
      throw new ResponseStatusException(BAD_REQUEST, "Template has no design file");
    String path =
        title.contains("/") ? title : "report-cards/" + title.replaceFirst("\\.html$", "");
    String bulkRequestId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("templateId", templateId);
    payload.put("standardId", standardId);
    payload.put("staff", staff == null ? Map.of() : staff);
    pdfBulkAsyncService.processRecords(
        records,
        path,
        templateType == null ? "REPORT_CARD" : templateType,
        userId,
        orgId,
        yearId,
        bulkRequestId,
        templateId,
        payload);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("bulkRequestId", bulkRequestId);
    result.put("totalStudents", records.size());
    result.put("skippedStudents", skipped);
    result.put("message", "Process started. You can track progress via status endpoint.");
    return ApiResponseDto.success("Bulk PDF generation started", result);
  }

  private ExcelMarks parseMarksWorkbook(
      Workbook workbook, Integer orgId, Integer yearId, Integer standardId) {
    Sheet sheet = workbook.getSheet("Marks");
    if (sheet == null && workbook.getNumberOfSheets() > 0) sheet = workbook.getSheetAt(0);
    if (sheet == null) throw new IllegalArgumentException("The file has no sheets");
    DataFormatter fmt = new DataFormatter();
    Row header = sheet.getRow(0);
    if (header == null) throw new IllegalArgumentException("Marks header row is missing");
    Map<String, Integer> columns = headers(header, fmt);
    Integer idCol = columns.get("studentid"),
        nameCol = columns.get("studentname"),
        attendanceCol = columns.get("attendance"),
        rankCol = columns.get("rank");
    if (idCol == null || nameCol == null || attendanceCol == null)
      throw new IllegalArgumentException(
          "This is not the report card marks sheet. Download the sheet for this class and fill that"
              + " in.");
    List<Integer> subjectCols = new ArrayList<>();
    for (int c = nameCol + 1; c < attendanceCol; c++)
      if (!cell(header, c, fmt).isBlank()) subjectCols.add(c);
    if (subjectCols.isEmpty())
      throw new IllegalArgumentException(
          "The sheet has no subject columns between Student Name and Attendance.");
    Row maxRow = sheet.getRow(1);
    Map<Integer, Double> maxima = new HashMap<>();
    for (int c : subjectCols) {
      String raw = maxRow == null ? "" : cell(maxRow, c, fmt);
      double max = raw.isBlank() ? 100 : Double.parseDouble(raw);
      if (max <= 0)
        throw new IllegalArgumentException("Invalid maximum marks for " + cell(header, c, fmt));
      maxima.put(c, max);
    }
    List<Map<String, Object>> classStudents =
        studentService.studentsByStandard(orgId, standardId, yearId);
    Map<Integer, Map<String, Object>> studentById = new HashMap<>();
    for (var student : classStudents) studentById.put(integer(student.get("id")), student);
    Set<Integer> seen = new HashSet<>();
    List<Map<String, Object>> records = new ArrayList<>();
    int skipped = 0;
    for (int r = 2; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null) continue;
      String idText = cell(row, idCol, fmt), name = cell(row, nameCol, fmt);
      boolean allBlank = subjectCols.stream().allMatch(c -> cell(row, c, fmt).isBlank());
      if (idText.isBlank() && name.isBlank() && allBlank) continue;
      Integer sid = integer(idText);
      if (sid == null || !studentById.containsKey(sid))
        throw new IllegalArgumentException("Row " + (r + 1) + ": Student ID is not in this class");
      if (!seen.add(sid))
        throw new IllegalArgumentException("Row " + (r + 1) + ": student appears more than once");
      if (allBlank) {
        skipped++;
        continue;
      }
      Map<String, Object> student = new LinkedHashMap<>(studentById.get(sid));
      student.put(
          "name",
          join(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
      List<Map<String, Object>> marks = new ArrayList<>();
      double total = 0, obtained = 0;
      for (int i = 0; i < subjectCols.size(); i++) {
        int c = subjectCols.get(i);
        String subject = cell(header, c, fmt), raw = cell(row, c, fmt);
        double max = maxima.get(c);
        Map<String, Object> mark = new LinkedHashMap<>();
        mark.put("serialNo", i + 1);
        mark.put("subject", subject);
        mark.put("total", max);
        if (raw.isBlank()) {
          mark.put("obtained", "-");
          mark.put("grade", "-");
          mark.put("remark", "-");
        } else if (Set.of("AB", "ABS", "ABSENT", "A")
            .contains(raw.toUpperCase(java.util.Locale.ROOT))) {
          total += max;
          mark.put("obtained", "AB");
          mark.put("grade", "AB");
          mark.put("remark", "Absent");
        } else {
          double value;
          try {
            value = Double.parseDouble(raw);
          } catch (Exception ex) {
            throw new IllegalArgumentException(
                "Row " + (r + 1) + ", " + subject + ": value is not a number (use AB for absent)");
          }
          if (value < 0 || value > max)
            throw new IllegalArgumentException(
                "Row " + (r + 1) + ", " + subject + ": marks must be between 0 and " + max);
          total += max;
          obtained += value;
          String grade = grade(value / max * 100);
          mark.put("obtained", value);
          mark.put("grade", grade);
          mark.put("remark", remark(grade));
        }
        marks.add(mark);
      }
      double percentage = total == 0 ? 0 : Math.round(obtained / total * 10000.0) / 100.0;
      Map<String, Object> summary = new LinkedHashMap<>();
      summary.put("totalMarks", total);
      summary.put("totalObtained", obtained);
      summary.put("percentage", percentage);
      summary.put("overallGrade", grade(percentage));
      summary.put("rank", rankCol == null ? "" : cell(row, rankCol, fmt));
      Map<String, Object> report = new LinkedHashMap<>();
      report.put("academicYear", yearId);
      report.put("termName", "Term Report");
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("student", student);
      data.put("marks", marks);
      data.put("summary", summary);
      data.put("report", report);
      data.put("school", Map.of());
      records.add(data);
    }
    return new ExcelMarks(records, skipped);
  }

  private String grade(double percentage) {
    return percentage >= 91
        ? "A1"
        : percentage >= 81
            ? "A2"
            : percentage >= 71
                ? "B1"
                : percentage >= 61
                    ? "B2"
                    : percentage >= 51
                        ? "C1"
                        : percentage >= 41 ? "C2" : percentage >= 33 ? "D" : "E";
  }

  private String remark(String grade) {
    return switch (grade) {
      case "A1" -> "Outstanding";
      case "A2" -> "Excellent";
      case "B1" -> "Very Good";
      case "B2" -> "Good";
      case "C1" -> "Fair";
      case "C2" -> "Satisfactory";
      default -> "Needs Improvement";
    };
  }

  private record ExcelMarks(List<Map<String, Object>> records, int skipped) {}

  private Map<String, Integer> headers(Row row, DataFormatter formatter) {
    Map<String, Integer> result = new HashMap<>();
    for (int c = 0; c < row.getLastCellNum(); c++)
      result.put(
          cell(row, c, formatter).replaceAll("[^A-Za-z0-9]", "").toLowerCase(java.util.Locale.ROOT),
          c);
    return result;
  }

  private String cell(Row row, Integer index, DataFormatter formatter) {
    if (index == null) return "";
    Cell cell = row.getCell(index);
    return cell == null ? "" : formatter.formatCellValue(cell).trim();
  }

  private byte[] decodeOrLoad(String key) {
    if (key.startsWith("data:application/pdf;base64,")) {
      try {
        return Base64.getDecoder().decode(key.substring(key.indexOf(',') + 1));
      } catch (IllegalArgumentException exception) {
        throw new ResponseStatusException(BAD_REQUEST, "Invalid PDF data");
      }
    }
    String filename = key.substring(key.lastIndexOf('/') + 1);
    if (filename.isBlank() || filename.contains("..") || filename.contains("\\"))
      throw new ResponseStatusException(BAD_REQUEST, "Invalid file key");
    java.nio.file.Path root = java.nio.file.Path.of("uploads").toAbsolutePath().normalize();
    java.nio.file.Path file = root.resolve(filename).normalize();
    if (!file.startsWith(root) || !java.nio.file.Files.isRegularFile(file))
      throw new ResponseStatusException(NOT_FOUND, "PDF file not found");
    try {
      return java.nio.file.Files.readAllBytes(file);
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not read PDF file");
    }
  }

  private Map<String, Object> mapConfig(ReportCardConfiguration config) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", config.getId());
    result.put("organization_id", config.getOrganizationId());
    result.put("academic_year_id", config.getAcademicYearId());
    result.put("template_id", config.getTemplateId());
    result.put("standard_id", config.getStandardId());
    result.put("config_data", config.getConfigData() == null ? Map.of() : config.getConfigData());
    result.put("is_published", config.isPublished());
    result.put("created_by", config.getCreatedBy());
    result.put("updated_by", config.getUpdatedBy());
    result.put("created_at", config.getCreatedAt());
    result.put("updated_at", config.getUpdatedAt());
    return result;
  }

  private Map<String, Object> mapDocument(GeneratedDocument document) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", document.getId());
    row.put("organization_id", document.getOrganizationId());
    row.put("academic_year_id", document.getAcademicYearId());
    row.put("pdf_options", jsonObject(document.getPdfOptions()));
    row.put("request_payload", jsonObject(document.getRequestPayload()));
    row.put("template_id", document.getTemplateId());
    row.put("template_type", document.getTemplateType());
    row.put("filename", document.getFilename());
    row.put("file_path", document.getFilePath());
    row.put("public_url", document.getPublicUrl());
    row.put("file_size", document.getFileSize());
    row.put("status", document.getStatus());
    row.put("error_message", document.getErrorMessage());
    row.put("generated_by", document.getGeneratedBy());
    row.put("data_json", jsonObject(document.getDataJson()));
    row.put("metadata", jsonObject(document.getMetadata()));
    row.put("is_bulk", document.getBulk());
    row.put("is_locked", document.getLocked());
    row.put("is_published", document.getPublished());
    row.put("bulk_count", document.getBulkCount());
    row.put("bulk_request_id", document.getBulkRequestId());
    row.put("created_at", document.getCreatedAt());
    row.put("updated_at", document.getUpdatedAt());
    row.put("reference_id", document.getReferenceId());
    return row;
  }

  private byte[] generatePdf(
      User user,
      com.ellifo.backend.entity.Standard standard,
      List<Map<String, Object>> students,
      String templateName) {
    String html = renderCardsHtml(templateName, user, standard, students);
    return pdfComponent.generate(html, Map.of());
  }

  private ApiResponseDto<Map<String, Object>> pdfResponse(byte[] pdf, int cardCount) {
    String dataUrl = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdf);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("public_url", dataUrl);
    result.put("file_path", dataUrl);
    result.put("cards", cardCount);
    return ApiResponseDto.success("Generated " + cardCount + " ID cards", result);
  }

  private String renderCardsHtml(
      String templateName,
      User user,
      com.ellifo.backend.entity.Standard standard,
      List<Map<String, Object>> students) {
    String designName =
        templateName == null || templateName.isBlank()
            ? "school_id_card"
            : templateName.substring(templateName.lastIndexOf('/') + 1);
    designName = designName.replaceFirst("\\.html$", "");
    if (!designName.matches("[A-Za-z0-9_-]+")) {
      throw new ResponseStatusException(BAD_REQUEST, "Invalid ID card template name");
    }

    String design;
    try {
      design =
          new String(
              new ClassPathResource("templates/id_card/" + designName + ".html")
                  .getInputStream()
                  .readAllBytes(),
              StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new ResponseStatusException(NOT_FOUND, "ID card template not found");
    }

    StringBuilder styles = new StringBuilder();
    Matcher styleMatcher = Pattern.compile("(?is)<style[^>]*>(.*?)</style>").matcher(design);
    while (styleMatcher.find()) styles.append(styleMatcher.group(1)).append('\n');
    Matcher bodyMatcher = Pattern.compile("(?is)<body[^>]*>(.*?)</body>").matcher(design);
    if (!bodyMatcher.find()) {
      throw new ResponseStatusException(BAD_REQUEST, "ID card template has no body");
    }
    String body = bodyMatcher.group(1);
    Map<String, Object> school = schoolData(user);
    Map<String, Object> report = new LinkedHashMap<>();
    report.put(
        "academicYear",
        standard.getAcademicYear() == null ? "" : standard.getAcademicYear().getName());
    Map<String, Object> signatures = new LinkedHashMap<>();
    signatures.put("principal", user.getOrganization().getPrincipalSignatureUrl());
    StringBuilder cards = new StringBuilder();
    for (Map<String, Object> student : students) {
      Map<String, Object> studentData = new LinkedHashMap<>(student);
      studentData.put(
          "name",
          join(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
      studentData.put("guardian_name", student.get("parent_name"));
      Map<String, Object> context = new LinkedHashMap<>();
      context.put("school", school);
      context.put("student", studentData);
      context.put("report", report);
      context.put("signatures", signatures);
      context.put("qrCodeDataUrl", "");
      try {
        Template compiled = handlebars.compileInline(body);
        cards
            .append("<section class='id-card-page'>")
            .append(compiled.apply(context))
            .append("</section>");
      } catch (IOException exception) {
        throw new ResponseStatusException(
            BAD_REQUEST, "Could not render the selected ID card template");
      }
    }
    return "<!doctype html><html><head><meta charset='utf-8'><style>"
        + styles
        + "@page{size:A4;margin:10mm}.id-card-page{page-break-after:always;break-after:page}"
        + ".id-card-page:last-child{page-break-after:auto;break-after:auto}</style></head><body>"
        + cards
        + "</body></html>";
  }

  private Map<String, Object> schoolData(User user) {
    var organization = user.getOrganization();
    Map<String, Object> school = new LinkedHashMap<>();
    school.put("name", organization.getName());
    school.put("address", organization.getAddress());
    school.put("phone", organization.getPhone());
    school.put("email", organization.getEmail());
    school.put("logo", organization.getLogoUrl());
    return school;
  }

  private String join(Object first, Object middle, Object last) {
    return List.of(text(first), text(middle), text(last)).stream()
        .filter(value -> !value.isBlank())
        .collect(java.util.stream.Collectors.joining(" "));
  }

  private String text(Object value) {
    return value == null ? "" : value.toString();
  }

  private Integer integer(Object value) {
    if (value instanceof Number number) return number.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      return null;
    }
  }
}
