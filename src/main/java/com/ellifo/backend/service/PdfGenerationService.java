package com.ellifo.backend.service;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.constants.DocumentTemplateType;
import com.ellifo.backend.constants.GeneratedDocumentStatus;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.PdfTemplateRequestDto;
import com.ellifo.backend.dto.PdfGenerationStatisticsResponseDto;
import com.ellifo.backend.dto.ReportCardConfigurationResponseDto;
import com.ellifo.backend.dto.GeneratedDocumentResponseDto;
import com.ellifo.backend.dto.PdfBulkStatusResponseDto;
import com.ellifo.backend.dto.DocumentLockResponseDto;
import com.ellifo.backend.dto.DeleteCountResponseDto;
import com.ellifo.backend.entity.GeneratedDocument;
import com.ellifo.backend.entity.ReportCardConfiguration;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.DocTemplateRepository;
import com.ellifo.backend.repository.GeneratedDocumentRepository;
import com.ellifo.backend.repository.ReportCardConfigurationRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.service.provider.IdCardDataProvider;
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
import org.springframework.beans.factory.annotation.Value;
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
  private final GeneratedDocumentRepository generatedDocumentRepository;
  private final ReportCardConfigurationRepository reportCardConfigurationRepository;
  private final PdfBulkAsyncService pdfBulkAsyncService;
  private final SubjectRepository subjectRepository;
  private final DocTemplateRepository docTemplateRepository;
  private final DocumentTemplateResourceService templateResources;
  private final ReportDataProviderService reportDataProviderService;
  private final IdCardDataProvider idCardDataProvider;
  private final Handlebars handlebars = new Handlebars();
  @Value("${app.pdf-upload-dir:uploads}")
  private String pdfUploadDirectory;

  @Transactional
  public ApiResponseDto<?> generateSingleReportCardFromExcel(
      Integer userId,
      byte[] fileBytes,
      Integer templateId,
      String templateType,
      Integer standardId,
      Integer studentId,
      Map<String, Object> staff) {
    if (fileBytes == null || fileBytes.length == 0 || templateId == null
        || standardId == null || studentId == null)
      throw new ResponseStatusException(BAD_REQUEST,
          "Upload the filled marks sheet and provide templateId, standardId, and studentId");
    if (!"REPORT_CARD".equalsIgnoreCase(templateType))
      throw new ResponseStatusException(BAD_REQUEST, "Only report cards accept an Excel marks sheet");

    Integer organizationId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    ReportCardSetup setup = reportCardSetup(organizationId, yearId, studentId, standardId, templateId);
    if (!takesExcelMarks(setup.template()))
      throw new ResponseStatusException(BAD_REQUEST, "This report card does not use an Excel marks sheet");
    ExcelMarks parsed = readReportCardExcelMarks(fileBytes, organizationId, yearId, standardId);
    Map<String, Object> data = parsed.records().stream()
        .filter(row -> Objects.equals(parseInteger(objectMap(row.get("student")).get("id")), studentId))
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(
            NOT_FOUND, "Selected student not found in uploaded marks sheet"));
    if (staff != null && !staff.isEmpty()) data.put("staff", staff);

    PdfTemplateRequestDto request = new PdfTemplateRequestDto();
    request.setTemplateId(templateId);
    request.setTemplateType(templateType);
    request.setStandardId(standardId);
    request.setStudentId(studentId);
    request.setConfig(Map.of("staff", staff == null ? Map.of() : staff));
    String templateKey = reportCardTemplatePath(setup.template().getTitle());
    return saveSingleReportCard(
        userId, organizationId, yearId, studentId, templateId, request, templateKey, data,
        setup.existingDocuments());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> generateClassIdCards(
      Integer userId, PdfTemplateRequestDto requestDto) {
    Integer standardId = requestDto.getStandardId();
    if (standardId == null) {
      throw new ResponseStatusException(BAD_REQUEST, "standard_id is required");
    }
    var batch = idCardDataProvider.prepareClassIdCardData(userId, standardId, requestDto.getStudentId());
    byte[] pdf = generatePdf(batch.user(), batch.standard(), batch.students(), requestDto.getTemplateName());
    return pdfResponse(pdf, batch.students().size());
  }

  @Transactional
  public ApiResponseDto<?> generateSingleIdCard(
      Integer userId, PdfTemplateRequestDto requestDto) {
    Integer organizationId = currentUserService.organizationId();
    Integer studentId = requestDto.getStudentId();
    String templateType = requestDto.getTemplateType();
    Integer templateId = requestDto.getTemplateId();
    Integer standardId = requestDto.getStandardId();
    if (studentId == null)
      throw new ResponseStatusException(BAD_REQUEST, "studentId is required");

    if ("REPORT_CARD".equalsIgnoreCase(templateType)) {
      return generateSingleReportCard(
          userId, organizationId, studentId, standardId, templateId, requestDto);
    }
    if ("ID_CARD".equalsIgnoreCase(templateType)) {
      var batch = idCardDataProvider.prepareStudentIdCardData(userId, studentId);
      if (templateId == null) {
        byte[] pdf = generatePdf(batch.user(), batch.standard(), batch.students(), requestDto.getTemplateName());
        return pdfResponse(pdf, batch.students().size());
      }
      if (!"ID_CARD".equals(studentDocumentTemplate(templateId).getType()))
        throw new ResponseStatusException(BAD_REQUEST, "Template type does not match the requested document type");
      if (standardId != null && !standardId.equals(batch.standard().getId()))
        throw new ResponseStatusException(BAD_REQUEST, "Student does not belong to the selected class");
      requestDto.setStandardId(batch.standard().getId());
      GeneratedDocument existing = editableStudentDocument(organizationId, currentUserService.academicYearId(),
          templateId, studentId, requestDto.getStandardId());
      byte[] pdf = generatePdf(batch.user(), batch.standard(), batch.students(), requestDto.getTemplateName());
      return storeStudentDocument(existing, userId, organizationId, studentId, requestDto, pdf,
          Map.of("student", batch.students().get(0)));
    }
    return generateSingleStudentDocument(userId, organizationId, studentId, requestDto);
  }

  /** Generates and records certificates and other provider-backed student documents. */
  private ApiResponseDto<?> generateSingleStudentDocument(
      Integer userId, Integer organizationId, Integer studentId, PdfTemplateRequestDto request) {
    String type = request.getTemplateType() == null ? "" : request.getTemplateType().toUpperCase(java.util.Locale.ROOT);
    if (!List.of("LC", "BF", "CERTIFICATE").contains(type))
      throw new ResponseStatusException(BAD_REQUEST, "Unsupported templateType");
    Integer templateId = request.getTemplateId();
    if (templateId == null) throw new ResponseStatusException(BAD_REQUEST, "templateId is required");
    var template = docTemplateRepository.findById(templateId)
        .filter(value -> value.getOrganizationId() == null || organizationId.equals(value.getOrganizationId()))
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    if (template.getType() == null || !type.equalsIgnoreCase(template.getType()))
      throw new ResponseStatusException(BAD_REQUEST, "Template type does not match the requested document type");
    String templateKey = resolveProviderTemplate(
        request.getTemplateName(), template.getTitle(), template.getDisplayName(), type);
    Map<String, Object> config = new LinkedHashMap<>(request.getConfig() == null ? Map.of() : request.getConfig());
    config.putAll(request.getExtensions());
    Integer yearId = currentUserService.academicYearId();
    if (request.getStandardId() == null) throw new ResponseStatusException(BAD_REQUEST, "standardId is required");
    config.put("standardId", request.getStandardId());
    if (studentService.studentsByStandard(organizationId, request.getStandardId(), yearId).stream()
        .noneMatch(row -> Objects.equals(parseInteger(row.get("id")), studentId)))
      throw new ResponseStatusException(BAD_REQUEST, "Student does not belong to the selected class");
    GeneratedDocument existing = editableStudentDocument(organizationId, yearId, templateId, studentId, request.getStandardId());
    Map<String, Object> data = reportDataProviderService.generate(templateKey, config, studentId, organizationId, yearId);
    try {
      byte[] pdf = pdfComponent.generate(handlebars.compileInline(templateResources.readHtml(templateKey)).apply(data), Map.of());
      return storeStudentDocument(existing, userId, organizationId, studentId, request, pdf, data);
    } catch (IOException exception) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not render document PDF");
    }
  }

  private com.ellifo.backend.entity.DocTemplate studentDocumentTemplate(Integer templateId) {
    var template = docTemplateRepository.findById(templateId)
        .filter(t -> t.getOrganizationId() == null || currentUserService.organizationId().equals(t.getOrganizationId()))
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    if (!List.of("ID_CARD", "LC", "BF", "CERTIFICATE").contains(template.getType()))
      throw new ResponseStatusException(BAD_REQUEST, "Select a student document template");
    return template;
  }

  /** Includes older single PDFs that stored the design name but not the template ID. */
  private List<GeneratedDocument> matchingStudentDocuments(Integer organizationId, Integer yearId,
      Integer templateId, Integer standardId) {
    var template = studentDocumentTemplate(templateId);
    String design = documentDesignKey(template.getTitle());
    return generatedDocumentRepository.findAllByOrganizationIdAndAcademicYearIdAndTemplateType(
        organizationId, yearId, template.getType()).stream()
        .filter(document -> Objects.equals(document.getTemplateId(), templateId)
            || document.getTemplateId() == null && !design.isEmpty()
                && design.equals(documentDesignKey(Objects.toString(
                    firstValue(objectMap(document.getRequestPayload()), "templateName", "template_name"), ""))))
        .filter(document -> {
          var payload = objectMap(document.getRequestPayload());
          Integer savedClass = parseInteger(firstValue(payload, "standardId", "standard_id", "classId", "class_id"));
          return savedClass == null || Objects.equals(savedClass, standardId);
        })
        .sorted(java.util.Comparator.comparing(GeneratedDocument::getUpdatedAt,
            java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
            .thenComparing(GeneratedDocument::getId, java.util.Comparator.reverseOrder()))
        .toList();
  }

  private String documentDesignKey(String value) {
    String name = Objects.toString(value, "").replace('\\', '/');
    return name.substring(name.lastIndexOf('/') + 1).replaceFirst("(?i)\\.html$", "");
  }

  private List<GeneratedDocument> studentDocuments(Integer templateId, Integer standardId, String type) {
    if (standardId == null) throw new ResponseStatusException(BAD_REQUEST, "standardId is required");
    var roster = studentService.studentsByStandard(currentUserService.organizationId(), standardId, currentUserService.academicYearId());
    var studentIds = roster.stream().map(row -> parseInteger(row.get("id"))).collect(java.util.stream.Collectors.toSet());
    Map<Integer, GeneratedDocument> latest = new LinkedHashMap<>();
    matchingStudentDocuments(currentUserService.organizationId(), currentUserService.academicYearId(), templateId, standardId).stream()
        .filter(d -> studentIds.contains(d.getReferenceId()))
        .forEach(d -> latest.putIfAbsent(d.getReferenceId(), d));
    return new ArrayList<>(latest.values());
  }

  private GeneratedDocument editableStudentDocument(Integer organizationId, Integer year, Integer template, Integer student, Integer standard) {
    var existing = matchingStudentDocuments(organizationId, year, template, standard).stream()
        .filter(d -> Objects.equals(d.getReferenceId(), student))
        .findFirst().orElseGet(GeneratedDocument::new);
    if (Boolean.TRUE.equals(existing.getPublished()) || Boolean.TRUE.equals(existing.getLocked()))
      throw new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Unpublish and unlock this document before regenerating it");
    return existing;
  }

  private ApiResponseDto<?> storeStudentDocument(GeneratedDocument document, Integer user, Integer organizationId,
      Integer student, PdfTemplateRequestDto request, byte[] pdf, Map<String, Object> data) {
    String filename = UUID.randomUUID() + ".pdf";
    try { writeGeneratedPdf(filename, pdf); }
    catch (IOException exception) { throw new ResponseStatusException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not save document PDF"); }
    Instant now = Instant.now();
    document.setOrganizationId(organizationId); document.setAcademicYearId(currentUserService.academicYearId());
    document.setTemplateId(request.getTemplateId()); document.setTemplateType(request.getTemplateType());
    document.setReferenceId(student); document.setFilename(request.getFilename() == null ? filename : request.getFilename());
    document.setFilePath("/uploads/" + filename); document.setPublicUrl("/uploads/" + filename);
    document.setFileSize(Integer.toString(pdf.length)); document.setStatus(GeneratedDocumentStatus.COMPLETED);
    document.setGeneratedBy(user); document.setDataJson(data); document.setRequestPayload(reportCardRequestPayload(request));
    document.setLocked(false); document.setPublished(false); document.setBulk(false); document.setErrorMessage(null);
    if (document.getCreatedAt() == null) document.setCreatedAt(now);
    document.setUpdatedAt(now);
    return ApiResponseDto.success("Document generated successfully", mapDocument(generatedDocumentRepository.save(document)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<Map<String, Object>>> studentDocumentStatuses(Integer templateId, Integer standardId) {
    var template = studentDocumentTemplate(templateId);
    Map<Integer, GeneratedDocument> byStudent = studentDocuments(templateId, standardId, template.getType()).stream()
        .collect(java.util.stream.Collectors.toMap(GeneratedDocument::getReferenceId, d -> d));
    List<Map<String, Object>> rows = new ArrayList<>();
    for (var student : studentService.studentsByStandard(currentUserService.organizationId(), standardId, currentUserService.academicYearId())) {
      Integer id = parseInteger(student.get("id")); var doc = byStudent.get(id);
      Map<String, Object> row = new LinkedHashMap<>(); row.put("studentId", id);
      row.put("status", doc == null ? "NOT_GENERATED" : doc.getStatus()); row.put("id", doc == null ? null : doc.getId());
      row.put("isPublished", doc != null && Boolean.TRUE.equals(doc.getPublished()));
      row.put("isLocked", doc != null && Boolean.TRUE.equals(doc.getLocked()));
      row.put("public_url", doc == null ? null : doc.getPublicUrl() != null ? doc.getPublicUrl() : doc.getFilePath()); rows.add(row);
    }
    return ApiResponseDto.success(rows);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> publishStudentDocuments(com.ellifo.backend.dto.ReportCardPublishRequestDto input) {
    var template = studentDocumentTemplate(input.templateId());
    var documents = studentDocuments(input.templateId(), input.standardId(), template.getType()).stream()
        .filter(d -> input.studentId() == null || Objects.equals(d.getReferenceId(), input.studentId())).toList();
    if (documents.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Generate documents before publishing");
    boolean published = Boolean.TRUE.equals(input.published());
    if (published && documents.stream().anyMatch(d -> d.getStatus() != GeneratedDocumentStatus.COMPLETED))
      throw new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Only completed documents can be published");
    documents.forEach(d -> { d.setPublished(published); d.setUpdatedAt(Instant.now()); });
    generatedDocumentRepository.saveAll(documents);
    return ApiResponseDto.success(Map.of("count", documents.size(), "published", published));
  }

  private ApiResponseDto<?> generateSingleReportCard(
      Integer userId,
      Integer organizationId,
      Integer studentId,
      Integer standardId,
      Integer templateId,
      PdfTemplateRequestDto request) {
    if (templateId == null || standardId == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateId and standardId are required");
    Integer yearId = currentUserService.academicYearId();
    ReportCardSetup setup = reportCardSetup(
        organizationId, yearId, studentId, standardId, templateId);
    Map<String, Object> config = singleReportCardConfig(setup.configuration(), request, standardId);
    String templateKey = resolveProviderTemplate(
        request.getTemplateName(), setup.template().getTitle(), setup.template().getDisplayName(), "REPORT_CARD");
    Map<String, Object> data = reportDataProviderService.generate(templateKey, config, studentId, organizationId,
        yearId);
    return saveSingleReportCard(
        userId, organizationId, yearId, studentId, templateId, request, templateKey, data,
        setup.existingDocuments());
  }

  /** Loads template configuration and previous records while enforcing the published-report guard. */
  private ReportCardSetup reportCardSetup(
      Integer organizationId, Integer yearId, Integer studentId, Integer standardId, Integer templateId) {
    var template = docTemplateRepository.findById(templateId)
        .filter(value -> value.getOrganizationId() == null
            || organizationId.equals(value.getOrganizationId()))
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    ReportCardConfiguration configuration = reportCardConfigurationRepository
        .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
            organizationId, yearId, templateId, standardId)
        .orElseThrow(() -> new ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT,
            "Save the report card configuration before generating reports"));
    List<GeneratedDocument> existing = generatedDocumentRepository
        .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(organizationId, yearId, templateId)
        .stream()
        .filter(document -> "REPORT_CARD".equals(document.getTemplateType()))
        .filter(document -> Objects.equals(document.getReferenceId(), studentId))
        .filter(document -> Objects.equals(
            parseInteger(objectMap(document.getRequestPayload()).get("standardId")), standardId))
        .toList();
    if (existing.stream().anyMatch(document -> Boolean.TRUE.equals(document.getPublished()))) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish this student report before regenerating it");
    }
    return new ReportCardSetup(template, configuration, existing);
  }

  /** Applies request overrides on top of the saved class report configuration. */
  private Map<String, Object> singleReportCardConfig(
      ReportCardConfiguration saved, PdfTemplateRequestDto request, Integer standardId) {
    Map<String, Object> config = new LinkedHashMap<>(
        saved.getConfigData() == null ? Map.of() : saved.getConfigData());
    if (request.getConfig() != null) config.putAll(request.getConfig());
    config.putAll(request.getExtensions());
    if (request.getTemplateName() != null) config.put("templateName", request.getTemplateName());
    if (request.getTemplateType() != null) config.put("templateType", request.getTemplateType());
    if (request.getTemplateId() != null) config.put("templateId", request.getTemplateId());
    if (request.getStudentId() != null) config.put("studentId", request.getStudentId());
    config.put("standardId", standardId);
    return config;
  }

  /** Renders the report and stores its generated document while preserving I/O error translation. */
  private ApiResponseDto<?> saveSingleReportCard(
      Integer userId,
      Integer organizationId,
      Integer yearId,
      Integer studentId,
      Integer templateId,
      PdfTemplateRequestDto request,
      String templateKey,
      Map<String, Object> data,
      List<GeneratedDocument> existing) {
    try {
      String source = templateResources.readHtml(templateKey);
      byte[] pdf = pdfComponent.generate(handlebars.compileInline(source).apply(data), Map.of());
      String filename = UUID.randomUUID() + ".pdf";
      GeneratedDocument document = existing.stream().findFirst().orElseGet(GeneratedDocument::new);
      writeGeneratedPdf(filename, pdf);
      prepareSingleReportDocument(
          document, organizationId, yearId, studentId, templateId, userId, filename, pdf, data, request);
      GeneratedDocumentResponseDto response = mapDocument(generatedDocumentRepository.save(document));
      return ApiResponseDto.success("Single report card PDF generated successfully", response);
    } catch (IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not render report card PDF");
    }
  }

  private void writeGeneratedPdf(String filename, byte[] pdf) throws IOException {
    java.nio.file.Path root = java.nio.file.Path.of(pdfUploadDirectory).toAbsolutePath().normalize();
    java.nio.file.Files.createDirectories(root);
    java.nio.file.Files.write(root.resolve(filename).normalize(), pdf);
  }

  private void prepareSingleReportDocument(
      GeneratedDocument document,
      Integer organizationId,
      Integer yearId,
      Integer studentId,
      Integer templateId,
      Integer userId,
      String filename,
      byte[] pdf,
      Map<String, Object> data,
      PdfTemplateRequestDto request) {
    Instant now = Instant.now();
    document.setOrganizationId(organizationId);
    document.setAcademicYearId(yearId);
    document.setTemplateId(templateId);
    document.setTemplateType("REPORT_CARD");
    document.setReferenceId(studentId);
    document.setFilename(request.getFilename() == null ? filename : request.getFilename());
    document.setFilePath("/uploads/" + filename);
    document.setPublicUrl("/uploads/" + filename);
    document.setFileSize(Integer.toString(pdf.length));
    document.setStatus(GeneratedDocumentStatus.COMPLETED);
    document.setGeneratedBy(userId);
    document.setDataJson(data);
    document.setRequestPayload(reportCardRequestPayload(request));
    document.setLocked(true);
    document.setPublished(false);
    document.setBulk(false);
    if (document.getCreatedAt() == null) document.setCreatedAt(now);
    document.setUpdatedAt(now);
  }

  private Map<String, Object> reportCardRequestPayload(PdfTemplateRequestDto request) {
    Map<String, Object> payload = new LinkedHashMap<>(request.getExtensions());
    payload.put("templateId", request.getTemplateId());
    payload.put("studentId", request.getStudentId());
    payload.put("standardId", request.getStandardId());
    payload.put("templateType", request.getTemplateType());
    payload.put("templateName", request.getTemplateName());
    payload.put("filename", request.getFilename());
    payload.put("config", request.getConfig());
    return payload;
  }

  private record ReportCardSetup(
      com.ellifo.backend.entity.DocTemplate template,
      ReportCardConfiguration configuration,
      List<GeneratedDocument> existingDocuments) {}

  @Transactional(readOnly = true)
  public ApiResponseDto<List<GeneratedDocumentResponseDto>> documents() {
    List<GeneratedDocumentResponseDto> rows = generatedDocumentRepository
        .findAllByOrganizationIdOrderByCreatedAtDesc(currentUserService.organizationId())
        .stream()
        .map(this::mapDocument)
        .toList();
    return ApiResponseDto.success("PDF generations fetched for organization", rows)
        .withExtra("count", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<GeneratedDocumentResponseDto>> documentsByType(String type) {
    List<GeneratedDocumentResponseDto> rows = generatedDocumentRepository
        .findAllByOrganizationIdAndTemplateTypeOrderByCreatedAtDesc(
            currentUserService.organizationId(), type)
        .stream()
        .map(this::mapDocument)
        .toList();
    return ApiResponseDto.success("PDF generations fetched by type", rows)
        .withExtra("count", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<PdfGenerationStatisticsResponseDto> statistics() {
    Integer orgId = currentUserService.organizationId();
    PdfGenerationStatisticsResponseDto stats = new PdfGenerationStatisticsResponseDto(
        generatedDocumentRepository.countByOrganizationId(orgId),
        generatedDocumentRepository.countByOrganizationIdAndStatus(orgId, GeneratedDocumentStatus.COMPLETED),
        generatedDocumentRepository.countByOrganizationIdAndStatusIn(orgId,
            List.of(GeneratedDocumentStatus.PENDING, GeneratedDocumentStatus.PROCESSING)),
        generatedDocumentRepository.countByOrganizationIdAndStatus(orgId, GeneratedDocumentStatus.FAILED));
    return ApiResponseDto.success("PDF generation statistics retrieved", stats);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<PdfBulkStatusResponseDto> bulkStatus(String bulkRequestId) {
    List<GeneratedDocumentResponseDto> rows = generatedDocumentRepository
        .findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
            currentUserService.organizationId(), bulkRequestId)
        .stream()
        .map(this::mapDocument)
        .toList();
    if (rows.isEmpty())
      throw new ResponseStatusException(NOT_FOUND, "Bulk request not found");
    long complete = rows.stream().filter(row -> GeneratedDocumentStatus.COMPLETED == row.status()).count();
    long failed = rows.stream().filter(row -> GeneratedDocumentStatus.FAILED == row.status()).count();
    PdfBulkStatusResponseDto data = new PdfBulkStatusResponseDto(
        bulkRequestId, rows.size(), complete, failed,
        complete + failed == rows.size() ? (failed == 0 ? "COMPLETED" : "FAILED") : "PROCESSING",
        rows);
    return ApiResponseDto.success("Bulk status retrieved", data);
  }

  @Transactional
  public ApiResponseDto<DocumentLockResponseDto> toggleLock(com.ellifo.backend.dto.DocumentLockRequestDto input) {
    Integer orgId = currentUserService.organizationId();
    Boolean locked = input.locked();
    if (locked == null)
      throw new ResponseStatusException(BAD_REQUEST, "is_locked is required");
    Integer id = input.id();
    String bulkId = input.bulkRequestId();
    List<Integer> idsRaw = input.ids();
    List<GeneratedDocument> documents;
    if (id != null)
      documents = generatedDocumentRepository
          .findByIdAndOrganizationId(id, orgId)
          .map(List::of)
          .orElse(List.of());
    else if (bulkId != null)
      documents = generatedDocumentRepository.findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
          orgId, bulkId);
    else if (idsRaw != null && !idsRaw.isEmpty()) {
      documents = generatedDocumentRepository.findAllByOrganizationIdAndIdIn(orgId, idsRaw);
    } else
      throw new ResponseStatusException(BAD_REQUEST, "id, ids, or bulkRequestId is required");
    documents.forEach(
        document -> {
          document.setLocked(locked);
          document.setUpdatedAt(Instant.now());
        });
    generatedDocumentRepository.saveAll(documents);
    int updated = documents.size();
    return ApiResponseDto.success(
        "Document lock status updated", new DocumentLockResponseDto(locked, updated));
  }

  @Transactional
  public ApiResponseDto<com.ellifo.backend.dto.IdResponseDto> deleteDocument(Integer id) {
    GeneratedDocument document = generatedDocumentRepository
        .findByIdAndOrganizationId(id, currentUserService.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(NOT_FOUND, "PDF generation record not found"));
    if (Boolean.TRUE.equals(document.getPublished()))
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT, "Unpublish this report before deleting it");
    generatedDocumentRepository.delete(document);
    return ApiResponseDto.success("PDF generation record deleted successfully", new com.ellifo.backend.dto.IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<DeleteCountResponseDto> deleteBulk(com.ellifo.backend.dto.BulkDocumentDeleteRequestDto input) {
    List<Integer> values = input.ids();
    if (values == null || values.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "ids must be a non-empty array");
    List<Integer> ids = values;
    if (ids.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "ids must contain document ids");
    int deleted = generatedDocumentRepository.deleteByOrganizationIdAndIdInAndPublishedFalse(
        currentUserService.organizationId(), ids);
    return ApiResponseDto.success(
        "PDF generation records deleted", new DeleteCountResponseDto(deleted));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<ReportCardConfigurationResponseDto>> reportCardConfigs() {
    List<ReportCardConfigurationResponseDto> rows = reportCardConfigurationRepository
        .findAllByOrganizationIdAndAcademicYearIdOrderByUpdatedAtDesc(
            currentUserService.organizationId(),
            currentUserService.academicYearId())
        .stream()
        .map(this::mapConfig)
        .toList();
    return ApiResponseDto.success("Report card configurations retrieved", rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<ReportCardConfigurationResponseDto> reportCardConfig(
      Integer templateId, Integer standardId) {
    ReportCardConfigurationResponseDto row = reportCardConfigurationRepository
        .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
            currentUserService.organizationId(),
            currentUserService.academicYearId(),
            templateId,
            standardId)
        .map(this::mapConfig)
        .orElse(null);
    return ApiResponseDto.success("Report card configuration retrieved", row);
  }

  @Transactional
  public ApiResponseDto<ReportCardConfigurationResponseDto> saveReportCardConfig(com.ellifo.backend.dto.ReportCardConfigRequestDto input) {
    Integer templateId = input.templateId(), standardId = input.standardId();
    Map<String, Object> config = input.config();
    if (templateId == null || standardId == null || config == null)
      throw new ResponseStatusException(
          BAD_REQUEST, "templateId, standardId, and config are required");
    Integer orgId = currentUserService.organizationId(),
        yearId = currentUserService.academicYearId();
    ReportCardConfiguration savedConfig = reportCardConfigurationRepository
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
    List<Map<String, Object>> students = studentService.studentsByStandard(
        orgId, standardId, currentUserService.academicYearId());
    List<GeneratedDocumentResponseDto> documents = generatedDocumentRepository
        .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(
            orgId, currentUserService.academicYearId(), templateId)
        .stream()
        .filter(
            d -> "REPORT_CARD".equals(d.getTemplateType())
                && Objects.equals(
                    parseInteger(objectMap(d.getRequestPayload()).get("standardId")),
                    standardId))
        .sorted(
            java.util.Comparator.comparing(
                GeneratedDocument::getUpdatedAt,
                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
        .map(this::mapDocument)
        .toList();
    Map<Integer, GeneratedDocumentResponseDto> byStudent = new LinkedHashMap<>();
    for (GeneratedDocumentResponseDto document : documents) {
      if (document.referenceId() != null)
        byStudent.putIfAbsent(document.referenceId(), document);
    }
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> student : students) {
      Integer studentId = parseInteger(student.get("id"));
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("studentId", studentId);
      item.put(
          "studentName",
          joinNameParts(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
      GeneratedDocumentResponseDto doc = byStudent.get(studentId);
      item.put("success", doc != null && GeneratedDocumentStatus.COMPLETED == doc.status());
      item.put("status", doc == null ? "NOT_GENERATED" : doc.status());
      item.put("isPublished", doc != null && Boolean.TRUE.equals(doc.published()));
      item.put("isLocked", doc == null || Boolean.TRUE.equals(doc.locked()));
      item.put("id", doc == null ? null : doc.id());
      item.put("public_url", doc == null ? null : doc.publicUrl());
      result.add(item);
    }
    return ApiResponseDto.success("Report card students retrieved", result);
  }

  @Transactional
  public ApiResponseDto<Map<String, Object>> publishReportCards(com.ellifo.backend.dto.ReportCardPublishRequestDto input) {
    Integer templateId = input.templateId(), standardId = input.standardId();
    Integer studentId = input.studentId();
    boolean published = Boolean.TRUE.equals(input.published());
    if (templateId == null || standardId == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateId and standardId are required");
    Integer orgId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    List<GeneratedDocument> docs = generatedDocumentRepository
        .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(orgId, yearId, templateId)
        .stream()
        .filter(
            d -> "REPORT_CARD".equals(d.getTemplateType())
                && Objects.equals(
                    parseInteger(objectMap(d.getRequestPayload()).get("standardId")),
                    standardId))
        .filter(d -> studentId == null || Objects.equals(d.getReferenceId(), studentId))
        .toList();
    if (published) {
      if (docs.stream().anyMatch(d -> d.getStatus() != GeneratedDocumentStatus.COMPLETED))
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
    List<GeneratedDocument> documents = generatedDocumentRepository
        .findAllByOrganizationIdAndAcademicYearIdAndTemplateId(
            currentUserService.organizationId(), currentUserService.academicYearId(), templateId)
        .stream()
        .filter(
            d -> "REPORT_CARD".equals(d.getTemplateType())
                && d.getStatus() == GeneratedDocumentStatus.COMPLETED)
        .filter(
            d -> Objects.equals(
                parseInteger(objectMap(d.getRequestPayload()).get("standardId")),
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
    if (DocumentTemplateType.REPORT_CARD.name().equals(type)
        || !java.util.Arrays.stream(DocumentTemplateType.values())
            .map(Enum::name).anyMatch(type::equals)
        || studentIds == null
        || studentIds.isEmpty()
        || ("CERTIFICATE".equals(type) && templateId == null))
      throw new ResponseStatusException(
          BAD_REQUEST, "supported templateType and studentIds are required");
    Map<Integer, GeneratedDocument> docs = generatedDocumentRepository
        .findAllByOrganizationIdOrderByCreatedAtDesc(currentUserService.organizationId()).stream()
        .filter(
            d -> type.equals(d.getTemplateType())
                && d.getStatus() == GeneratedDocumentStatus.COMPLETED)
        .filter(d -> Objects.equals(d.getAcademicYearId(), currentUserService.academicYearId()))
        .filter(d -> templateId == null || Objects.equals(d.getTemplateId(), templateId))
        .filter(d -> studentIds.contains(d.getReferenceId()))
        .collect(
            java.util.stream.Collectors.toMap(
                GeneratedDocument::getReferenceId, d -> d, (newest, older) -> newest));
    List<GeneratedDocument> selected = studentIds.stream().map(docs::get).filter(Objects::nonNull).toList();
    return mergeDocuments(
        selected,
        "No generated documents are available to combine",
        "No readable student PDFs are available");
  }

  private byte[] mergeDocuments(
      List<GeneratedDocument> documents, String noneMessage, String unreadableMessage) {
    if (documents.isEmpty())
      throw new ResponseStatusException(NOT_FOUND, noneMessage);
    try (var output = new java.io.ByteArrayOutputStream()) {
      PDFMergerUtility merger = new PDFMergerUtility();
      merger.setDestinationStream(output);
      int added = 0;
      for (GeneratedDocument document : documents) {
        String key = java.util.Objects.toString(document.getPublicUrl(), null);
        if (key.isBlank())
          key = java.util.Objects.toString(document.getFilePath(), null);
        if (key.isBlank())
          key = java.util.Objects.toString(document.getFilename(), null);
        if (key.isBlank())
          continue;
        merger.addSource(new RandomAccessReadBuffer(decodeOrLoad(key)));
        added++;
      }
      if (added == 0)
        throw new ResponseStatusException(NOT_FOUND, unreadableMessage);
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
    String key = java.util.Objects.toString(input.get("key"), null);
    if (key == null)
      throw new ResponseStatusException(BAD_REQUEST, "key is required");
    return decodeOrLoad(key);
  }

  @Transactional(readOnly = true)
  public byte[] downloadBulk(Map<String, Object> input) {
    String bulkId = java.util.Objects.toString(input.get("bulkRequestId"), null);
    if (bulkId == null)
      throw new ResponseStatusException(BAD_REQUEST, "bulkRequestId is required");
    List<GeneratedDocumentResponseDto> docs = generatedDocumentRepository
        .findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
            currentUserService.organizationId(), bulkId)
        .stream()
        .filter(d -> d.getStatus() == GeneratedDocumentStatus.COMPLETED)
        .map(this::mapDocument)
        .toList();
    if (docs.isEmpty())
      throw new ResponseStatusException(NOT_FOUND, "Bulk documents not found");
    try (var output = new java.io.ByteArrayOutputStream();
        var zip = new java.util.zip.ZipOutputStream(output)) {
      for (GeneratedDocumentResponseDto doc : docs) {
        String key = java.util.Objects.toString(doc.publicUrl(), null);
        if (key == null)
          key = java.util.Objects.toString(doc.filePath(), null);
        if (key == null)
          continue;
        zip.putNextEntry(
            new java.util.zip.ZipEntry(
                doc.filename() == null
                    ? UUID.randomUUID() + ".pdf"
                    : doc.filename()));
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
  public ApiResponseDto<Map<String, Object>> generateTemplate(PdfTemplateRequestDto requestDto) {
    String templateName = requestDto.getTemplateName();
    Map<String, Object> rawData = requestDto.getData();
    if (templateName == null || rawData == null)
      throw new ResponseStatusException(BAD_REQUEST, "templateName and data are required");
    String relative = templateName.replace('\\', '/');
    if (relative.startsWith("/") || relative.contains(".."))
      throw new ResponseStatusException(BAD_REQUEST, "Invalid template name");
    try {
      String source = templateResources.readHtml(relative);
      Map<String, Object> data = new LinkedHashMap<>();
      data.putAll(rawData);
      Template compiled = handlebars.compileInline(source);
      byte[] pdf = pdfComponent.generate(compiled.apply(data), Map.of());
      String dataUrl = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdf);
      Map<String, Object> output = new LinkedHashMap<>();
      output.put("public_url", dataUrl);
      output.put("file_path", dataUrl);
      output.put(
          "filename",
          requestDto.getFilename() == null
              ? "generated_document.pdf"
              : requestDto.getFilename());
      return ApiResponseDto.success("PDF generated successfully", output);
    } catch (IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
          "Could not render PDF template");
    }
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> startProviderBulk(
      Integer userId, PdfTemplateRequestDto requestDto) {
    ProviderBulkContext context = providerBulkContext(requestDto);
    List<Integer> studentIds = studentsForProviderBulk(
        context.organizationId(), context.standardId(), context.academicYearId());
    if (studentIds.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST, "No students found for processing");
    String bulk = requestDto.getBulkRequestId();
    if (bulk == null)
      bulk = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    pdfBulkAsyncService.processProviderJob(
        studentIds, context.config(), context.templateKey(), context.templateType(), userId,
        context.organizationId(), context.academicYearId(), context.templateId(), bulk);
    return providerBulkStartedResponse(bulk, studentIds.size());
  }

  /** Resolves the template, report settings, standard, and final configuration for a bulk job. */
  private ProviderBulkContext providerBulkContext(PdfTemplateRequestDto request) {
    Integer templateId = request.getTemplateId();
    if (templateId == null) throw new ResponseStatusException(BAD_REQUEST, "templateId is required");
    Integer organizationId = currentUserService.organizationId();
    Integer yearId = currentUserService.academicYearId();
    var template = docTemplateRepository.findById(templateId)
        .filter(value -> value.getOrganizationId() == null
            || organizationId.equals(value.getOrganizationId()))
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
    if (takesExcelMarks(template)) {
      throw new ResponseStatusException(
          BAD_REQUEST,
          "This report card takes marks from an Excel sheet. Upload the filled sheet to generate it.");
    }
    Map<String, Object> config = new LinkedHashMap<>(
        request.getConfig() == null ? Map.of() : request.getConfig());
    config.putAll(request.getExtensions());
    Integer standardId = request.getStandardId();
    if (standardId == null) {
      standardId = parseInteger(firstValue(config, "standardId", "standard_id", "classId", "class_id"));
    }
    if (standardId == null) throw new ResponseStatusException(BAD_REQUEST, "standardId is required");
    standardRepository.findByIdAndOrganization_Id(standardId, organizationId)
        .filter(standard -> standard.getAcademicYear() != null
            && Objects.equals(standard.getAcademicYear().getId(), yearId))
        .orElseThrow(() -> new ResponseStatusException(
            NOT_FOUND, "Class not found in the current academic year"));
    String type = request.getTemplateType() == null ? template.getType() : request.getTemplateType();
    ReportCardConfiguration saved = reportCardConfigurationRepository
        .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
            organizationId, yearId, templateId, standardId)
        .orElse(null);
    validateProviderBulkConfiguration(saved, type);
    if (saved != null && saved.getConfigData() != null) {
      config = new LinkedHashMap<>(saved.getConfigData());
      config.put("templateId", templateId);
      config.put("standardId", standardId);
    }
    String templateKey = resolveProviderTemplate(
        request.getTemplateName(), template.getTitle(), template.getDisplayName(), type);
    return new ProviderBulkContext(
        organizationId, yearId, templateId, standardId, type, templateKey, config);
  }

  private void validateProviderBulkConfiguration(ReportCardConfiguration saved, String templateType) {
    if (saved != null && saved.isPublished()) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish the class reports before generating them again");
    }
    if (saved == null && "REPORT_CARD".equalsIgnoreCase(templateType)) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Save the report card configuration before generating reports");
    }
  }

  /** Gets the class student IDs used as the provider job's records. */
  private List<Integer> studentsForProviderBulk(
      Integer organizationId, Integer standardId, Integer academicYearId) {
    return studentService.studentsByStandard(organizationId, standardId, academicYearId).stream()
        .map(row -> parseInteger(row.get("id")))
        .filter(Objects::nonNull)
        .toList();
  }

  private ApiResponseDto<Map<String, Object>> providerBulkStartedResponse(
      String bulkRequestId, int studentCount) {
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("bulkRequestId", bulkRequestId);
    response.put("totalStudents", studentCount);
    response.put("message", "Process started. You can track progress via status endpoint.");
    return ApiResponseDto.success("Bulk PDF generation started", response);
  }

  private record ProviderBulkContext(
      Integer organizationId,
      Integer academicYearId,
      Integer templateId,
      Integer standardId,
      String templateType,
      String templateKey,
      Map<String, Object> config) {}

  private boolean takesExcelMarks(com.ellifo.backend.entity.DocTemplate template) {
    Object raw = template.getSchemaData() == null ? null : template.getSchemaData().get("config");
    if (!(raw instanceof Map<?, ?> fields))
      return false;
    return fields.values().stream()
        .anyMatch(
            value -> value instanceof Map<?, ?> field
                && "excel".equalsIgnoreCase(String.valueOf(field.get("type"))));
  }

  private String resolveProviderTemplate(
      Object requested, String title, String displayName, String type) {
    String cleanType = type == null ? "" : type.toUpperCase(java.util.Locale.ROOT);
    List<String> folders = switch (cleanType) {
      case "REPORT_CARD" -> List.of("report-cards", "report_card");
      case "ID_CARD" -> List.of("id_card");
      case "LC" -> List.of("lc", "LC");
      case "BF" -> List.of("BF", "bf");
      case "CERTIFICATE" -> List.of("certificate", "certificates");
      default -> List.of(cleanType.toLowerCase(java.util.Locale.ROOT));
    };
    List<String> candidates = new ArrayList<>();
    if (requested != null)
      candidates.add(requested.toString());
    for (String name : List.of(title == null ? "" : title, displayName == null ? "" : displayName)) {
      if (name.isBlank())
        continue;
      String base = name.replaceFirst("(?i)\\.html$", "");
      candidates.add(name);
      candidates.add(base);
      if (!base.contains("/"))
        for (String folder : folders)
          candidates.add(folder + "/" + base);
    }
    for (String candidate : new java.util.LinkedHashSet<>(candidates)) {
      String relative = candidate.replace('\\', '/').replaceFirst("(?i)\\.html$", "");
      if (relative.startsWith("/") || relative.contains(".."))
        continue;
      if (!templateResources.exists(relative))
        continue;
      String key = relative.toLowerCase(java.util.Locale.ROOT);
      boolean known = key.contains("report-cards/")
          || key.contains("report_card/")
          || key.startsWith("student")
          || key.startsWith("id_card/")
          || key.startsWith("lc/")
          || key.startsWith("bf/")
          || key.startsWith("certificate/");
      if (known)
        return relative;
    }
    throw new ResponseStatusException(
        BAD_REQUEST, "No generator found for template \"" + title + "\"");
  }

  private Object firstValue(Map<String, Object> map, String... keys) {
    for (String key : keys)
      if (map.get(key) != null)
        return map.get(key);
    return null;
  }

  private Map<String, Object> objectMap(Object value) {
    value = jsonObject(value);
    if (!(value instanceof Map<?, ?> map))
      return Map.of();
    Map<String, Object> result = new LinkedHashMap<>();
    map.forEach((k, v) -> result.put(String.valueOf(k), v));
    return result;
  }

  private Object jsonObject(Object value) {
    if (value instanceof com.fasterxml.jackson.databind.JsonNode node) {
      if (node.isTextual())
        return jsonObject(node.textValue());
      return new com.fasterxml.jackson.databind.ObjectMapper().convertValue(node, Object.class);
    }
    if (!(value instanceof String json))
      return value;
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
    if (orgId == null)
      throw new ResponseStatusException(NOT_FOUND, "Organization not found");
    String bulkRequestId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    pdfBulkAsyncService.processRecords(
        records,
        templateName,
        templateType,
        userId,
        orgId,
        currentUserService.academicYearId(),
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
    var standard = standardRepository
        .findByIdAndOrganization_Id(standardId, orgId)
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Class not found"));
    List<Map<String, Object>> students = studentService.studentsByStandard(
        orgId, standardId, currentUserService.academicYearId());
    if (students.isEmpty())
      throw new ResponseStatusException(
          BAD_REQUEST, "This class has no students in the current academic year");
    List<String> subjects = subjectRepository
        .findAllByOrganization_IdAndStandard_IdAndActiveTrueOrderByIdAsc(orgId, standardId)
        .stream()
        .map(com.ellifo.backend.entity.Subject::getName)
        .toList();
    if (subjects.isEmpty())
      subjects = List.of("Subject 1", "Subject 2", "Subject 3");
    try (Workbook workbook = new XSSFWorkbook();
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
      Sheet marks = workbook.createSheet("Marks");
      marks.createFreezePane(3, 2);
      addMarksSheetHeadings(marks, subjects);
      Row max = marks.createRow(1);
      max.createCell(0).setCellValue("MAX");
      max.createCell(2).setCellValue("Maximum marks →");
      for (int i = 0; i < subjects.size(); i++)
        max.createCell(i + 3).setCellValue(100);
      addMarksSheetStudents(marks, students);
      addMarksSheetDetails(workbook, standard);
      for (int i = 0; i < 3 + subjects.size() + 2; i++)
        marks.autoSizeColumn(i);
      workbook.write(output);
      return output.toByteArray();
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
          "Could not create the marks sheet");
    }
  }

  /** Builds the stable columns consumed by the report-card marks importer. */
  private void addMarksSheetHeadings(Sheet sheet, List<String> subjects) {
    Row header = sheet.createRow(0);
    int column = 0;
    for (String title : List.of("Student ID", "Roll No", "Student Name"))
      header.createCell(column++).setCellValue(title);
    for (String subject : subjects) header.createCell(column++).setCellValue(subject);
    header.createCell(column++).setCellValue("Attendance");
    header.createCell(column).setCellValue("Rank");
  }

  /** Writes the class roster so uploaded marks can be matched by student ID. */
  private void addMarksSheetStudents(Sheet sheet, List<Map<String, Object>> students) {
    for (int index = 0; index < students.size(); index++) {
      Map<String, Object> student = students.get(index);
      Row row = sheet.createRow(index + 2);
      row.createCell(0).setCellValue(String.valueOf(student.get("id")));
      row.createCell(1).setCellValue(java.util.Objects.toString(student.get("roll_number"), null));
      row.createCell(2)
          .setCellValue(
              joinNameParts(
                  student.get("first_name"), student.get("middle_name"), student.get("last_name")));
    }
  }

  private void addMarksSheetDetails(
      Workbook workbook, com.ellifo.backend.entity.Standard standard) {
    Sheet details = workbook.createSheet("Details");
    details.createRow(0).createCell(0).setCellValue("Term / exam name");
    details.getRow(0).createCell(1).setCellValue("Term 1");
    details.createRow(1).createCell(0).setCellValue("Academic year");
    details
        .getRow(1)
        .createCell(1)
        .setCellValue(
            standard.getAcademicYear() == null ? "" : standard.getAcademicYear().getName());
  }

  private List<Map<String, Object>> preschoolRecords(Workbook workbook) {
    Sheet sheet = workbook.getSheetAt(0);
    if (sheet == null)
      return List.of();
    DataFormatter formatter = new DataFormatter();
    Row header = sheet.getRow(0);
    if (header == null)
      throw new IllegalArgumentException("Header row is missing");
    Map<String, Integer> columns = headers(header, formatter);
    if (!columns.containsKey("studentid") || !columns.containsKey("name"))
      throw new IllegalArgumentException("Required columns studentId and name are missing");
    List<Map<String, Object>> records = new ArrayList<>();
    for (int i = 1; i <= sheet.getLastRowNum(); i++) {
      Row row = sheet.getRow(i);
      if (row == null)
        continue;
      String sid = cell(row, columns.get("studentid"), formatter);
      if (sid.isBlank())
        continue;
      Map<String, Object> student = new LinkedHashMap<>();
      student.put("studentId", sid);
      student.put("name", cell(row, columns.get("name"), formatter));
      student.put("section", cell(row, columns.get("section"), formatter));
      student.put("rollNumber", cell(row, columns.get("rollnumber"), formatter));
      Map<String, Object> grades = new LinkedHashMap<>(), skills = new LinkedHashMap<>();
      for (String key : List.of("language", "mathematics", "science", "socialStudies", "art", "physical"))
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
    Sheet sheet = workbook.getNumberOfSheets() > 1 ? workbook.getSheetAt(1) : workbook.getSheetAt(0);
    if (sheet == null)
      return List.of();
    DataFormatter formatter = new DataFormatter();
    ClassXiHeaders headers = classXiHeaders(sheet, formatter);
    List<Map<String, Object>> records = new ArrayList<>();
    for (int r = 2; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null)
        continue;
      Map<String, Object> record = classXiRecord(row, headers, formatter);
      if (record != null) records.add(record);
    }
    return records;
  }

  /** Reads the two-row Class XI header where subject names span several marks columns. */
  private ClassXiHeaders classXiHeaders(Sheet sheet, DataFormatter formatter) {
    Row subjectsRow = sheet.getRow(0), fieldsRow = sheet.getRow(1);
    if (subjectsRow == null || fieldsRow == null)
      throw new IllegalArgumentException(
          "Class XI workbook requires subject and field header rows");
    int width = Math.max(subjectsRow.getLastCellNum(), fieldsRow.getLastCellNum());
    int studentIdColumn = -1;
    List<String> subjects = new ArrayList<>(), fields = new ArrayList<>();
    String currentSubject = "";
    for (int column = 0; column < width; column++) {
      String subject = cell(subjectsRow, column, formatter);
      String field = cell(fieldsRow, column, formatter);
      if (!subject.isBlank()) currentSubject = subject;
      subjects.add(currentSubject);
      fields.add(field);
      if ("studentid".equalsIgnoreCase(field)) studentIdColumn = column;
    }
    if (studentIdColumn < 0)
      throw new IllegalArgumentException("studentId column not found in field header row");
    return new ClassXiHeaders(studentIdColumn, subjects, fields);
  }

  /** Converts one populated student row into the report-card provider's expected shape. */
  private Map<String, Object> classXiRecord(
      Row row, ClassXiHeaders headers, DataFormatter formatter) {
    String studentId = cell(row, headers.studentIdColumn(), formatter);
    if (studentId.isBlank()) return null;
    Map<String, Map<String, Object>> marksBySubject = new LinkedHashMap<>();
    for (int column = 0; column < headers.subjects().size(); column++) {
      String subject = headers.subjects().get(column);
      String field = headers.fields().get(column);
      if (column == headers.studentIdColumn() || field.isBlank() || subject.isBlank()) continue;
      String value = cell(row, column, formatter);
      if (!value.isBlank())
        marksBySubject.computeIfAbsent(subject, ignored -> new LinkedHashMap<>()).put(field, value);
    }
    List<Map<String, Object>> subjectList = classXiSubjectRows(marksBySubject);
    Map<String, Object> record = new LinkedHashMap<>();
    record.put("student", Map.of("studentId", studentId));
    record.put("subjects", subjectList);
    record.put("activities", List.of());
    return record;
  }

  private List<Map<String, Object>> classXiSubjectRows(
      Map<String, Map<String, Object>> marksBySubject) {
    List<Map<String, Object>> subjects = new ArrayList<>();
    marksBySubject.forEach(
        (name, marks) -> {
          marks.put("name", name);
          subjects.add(marks);
        });
    return subjects;
  }

  private record ClassXiHeaders(
      int studentIdColumn, List<String> subjects, List<String> fields) {}

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, Object>> startReportCardExcelBulk(
      Integer userId,
      byte[] fileBytes,
      Integer templateId,
      String templateType,
      Integer standardId,
      Map<String, Object> staff) {
    validateReportCardExcelRequest(fileBytes, templateId, standardId);
    Integer orgId = currentUserService.organizationId(),
        yearId = currentUserService.academicYearId();
    ReportCardExcelSetup setup = reportCardExcelSetup(orgId, yearId, templateId, standardId);
    ExcelMarks parsedMarks = readReportCardExcelMarks(fileBytes, orgId, yearId, standardId);
    List<Map<String, Object>> records = parsedMarks.records();
    requireReportCardRows(records);
    String path = reportCardTemplatePath(setup.template().getTitle());
    String bulkRequestId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    pdfBulkAsyncService.processRecords(
        records,
        path,
        templateType == null ? "REPORT_CARD" : templateType,
        userId,
        orgId,
        yearId,
        bulkRequestId,
        templateId,
        reportCardBulkPayload(templateId, standardId, staff));
    return reportCardBulkStartedResponse(bulkRequestId, records.size(), parsedMarks.skipped());
  }

  private ReportCardExcelSetup reportCardExcelSetup(
      Integer organizationId, Integer yearId, Integer templateId, Integer standardId) {
    var template = reportCardExcelTemplate(templateId, organizationId);
    ReportCardConfiguration configuration = reportCardConfigurationRepository
        .findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
            organizationId, yearId, templateId, standardId)
        .orElseThrow(() -> new ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT,
            "Save the report card configuration before generating reports"));
    if (configuration.isPublished())
      throw new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "Unpublish class reports before generating them again");
    return new ReportCardExcelSetup(template, configuration);
  }

  private void requireReportCardRows(List<Map<String, Object>> records) {
    if (records.isEmpty())
      throw new ResponseStatusException(BAD_REQUEST,
          "No marks found. Fill in marks for at least one student.");
  }

  private String reportCardTemplatePath(String title) {
    if (title == null || title.isBlank())
      throw new ResponseStatusException(BAD_REQUEST, "Template has no design file");
    return title.contains("/") ? title : "report-cards/" + title.replaceFirst("\\.html$", "");
  }

  private Map<String, Object> reportCardBulkPayload(
      Integer templateId, Integer standardId, Map<String, Object> staff) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("templateId", templateId);
    payload.put("standardId", standardId);
    payload.put("staff", staff == null ? Map.of() : staff);
    return payload;
  }

  private ApiResponseDto<Map<String, Object>> reportCardBulkStartedResponse(
      String bulkRequestId, int totalStudents, int skippedStudents) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("bulkRequestId", bulkRequestId);
    result.put("totalStudents", totalStudents);
    result.put("skippedStudents", skippedStudents);
    result.put("message", "Process started. You can track progress via status endpoint.");
    return ApiResponseDto.success("Bulk PDF generation started", result);
  }

  private record ReportCardExcelSetup(
      com.ellifo.backend.entity.DocTemplate template,
      ReportCardConfiguration configuration) {}

  private void validateReportCardExcelRequest(byte[] fileBytes, Integer templateId, Integer standardId) {
    if (fileBytes == null || fileBytes.length == 0 || templateId == null || standardId == null)
      throw new ResponseStatusException(
          BAD_REQUEST, "Upload the filled marks sheet and provide templateId and standardId");
  }

  private com.ellifo.backend.entity.DocTemplate reportCardExcelTemplate(
      Integer templateId, Integer organizationId) {
    return docTemplateRepository
        .findById(templateId)
        .filter(template ->
            template.getOrganizationId() == null
                || organizationId.equals(template.getOrganizationId()))
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Template not found"));
  }

  /** Keeps workbook parsing failures mapped to the existing API error response. */
  private ExcelMarks readReportCardExcelMarks(
      byte[] fileBytes, Integer organizationId, Integer yearId, Integer standardId) {
    try (Workbook workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(fileBytes))) {
      return parseMarksWorkbook(workbook, organizationId, yearId, standardId);
    } catch (ResponseStatusException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new ResponseStatusException(
          BAD_REQUEST, "Could not read the report card marks sheet: " + exception.getMessage());
    }
  }

  private ExcelMarks parseMarksWorkbook(
      Workbook workbook, Integer orgId, Integer yearId, Integer standardId) {
    Sheet sheet = marksSheet(workbook);
    DataFormatter fmt = new DataFormatter();
    Row header = sheet.getRow(0);
    if (header == null)
      throw new IllegalArgumentException("Marks header row is missing");
    Map<String, Integer> columns = headers(header, fmt);
    MarksColumns markColumns = marksColumns(columns);
    List<Integer> subjectColumns = subjectColumns(header, markColumns, fmt);
    Map<Integer, Double> maximumMarks = maximumMarks(sheet.getRow(1), header, subjectColumns, fmt);
    Map<Integer, Map<String, Object>> studentsById = studentsById(orgId, standardId, yearId);
    return parseStudentMarkRows(
        sheet, header, fmt, markColumns, subjectColumns, maximumMarks, studentsById, yearId);
  }

  /** Selects the named Marks worksheet or the first worksheet when the name was changed. */
  private Sheet marksSheet(Workbook workbook) {
    Sheet sheet = workbook.getSheet("Marks");
    if (sheet == null && workbook.getNumberOfSheets() > 0) sheet = workbook.getSheetAt(0);
    if (sheet == null) throw new IllegalArgumentException("The file has no sheets");
    return sheet;
  }

  /** Resolves and validates the student identifier, name, attendance, and rank columns. */
  private MarksColumns marksColumns(Map<String, Integer> columns) {
    Integer id = columns.get("studentid");
    Integer name = columns.get("studentname");
    Integer attendance = columns.get("attendance");
    Integer rank = columns.get("rank");
    if (id == null || name == null || attendance == null) {
      throw new IllegalArgumentException(
          "This is not the report card marks sheet. Download the sheet for this class and fill that in.");
    }
    return new MarksColumns(id, name, attendance, rank);
  }

  /** Finds subject columns between Student Name and Attendance and requires at least one. */
  private List<Integer> subjectColumns(Row header, MarksColumns columns, DataFormatter formatter) {
    List<Integer> subjectColumns = new ArrayList<>();
    for (int column = columns.name() + 1; column < columns.attendance(); column++) {
      if (!cell(header, column, formatter).isBlank()) subjectColumns.add(column);
    }
    if (subjectColumns.isEmpty()) {
      throw new IllegalArgumentException(
          "The sheet has no subject columns between Student Name and Attendance.");
    }
    return subjectColumns;
  }

  /** Reads per-subject maximum marks from the worksheet's maximum row, defaulting blanks to 100. */
  private Map<Integer, Double> maximumMarks(
      Row maxRow, Row header, List<Integer> subjectColumns, DataFormatter formatter) {
    Map<Integer, Double> maximumMarks = new HashMap<>();
    for (int column : subjectColumns) {
      String raw = maxRow == null ? "" : cell(maxRow, column, formatter);
      double maximum = raw.isBlank() ? 100 : Double.parseDouble(raw);
      if (maximum <= 0) {
        throw new IllegalArgumentException(
            "Invalid maximum marks for " + cell(header, column, formatter));
      }
      maximumMarks.put(column, maximum);
    }
    return maximumMarks;
  }

  /** Loads the class roster once so uploaded student IDs are checked without per-row database reads. */
  private Map<Integer, Map<String, Object>> studentsById(
      Integer organizationId, Integer standardId, Integer academicYearId) {
    Map<Integer, Map<String, Object>> studentsById = new HashMap<>();
    for (Map<String, Object> student :
        studentService.studentsByStandard(organizationId, standardId, academicYearId)) {
      studentsById.put(parseInteger(student.get("id")), student);
    }
    return studentsById;
  }

  /** Parses each non-header workbook row and counts students whose marks are entirely blank. */
  private ExcelMarks parseStudentMarkRows(
      Sheet sheet,
      Row header,
      DataFormatter formatter,
      MarksColumns columns,
      List<Integer> subjectColumns,
      Map<Integer, Double> maximumMarks,
      Map<Integer, Map<String, Object>> studentsById,
      Integer academicYearId) {
    Set<Integer> seen = new HashSet<>();
    List<Map<String, Object>> records = new ArrayList<>();
    int skipped = 0;
    for (int r = 2; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null)
        continue;
      String idText = cell(row, columns.id(), formatter);
      String name = cell(row, columns.name(), formatter);
      boolean allBlank = subjectColumns.stream()
          .allMatch(column -> cell(row, column, formatter).isBlank());
      if (idText.isBlank() && name.isBlank() && allBlank)
        continue;
      Integer sid = parseInteger(idText);
      if (sid == null || !studentsById.containsKey(sid))
        throw new IllegalArgumentException("Row " + (r + 1) + ": Student ID is not in this class");
      if (!seen.add(sid))
        throw new IllegalArgumentException("Row " + (r + 1) + ": student appears more than once");
      if (allBlank) {
        skipped++;
        continue;
      }
      Map<String, Object> student = new LinkedHashMap<>(studentsById.get(sid));
      student.put(
          "name",
          joinNameParts(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
      records.add(studentReportCardRecord(
          row, header, formatter, columns, subjectColumns, maximumMarks,
          student, academicYearId, r + 1));
    }
    return new ExcelMarks(records, skipped);
  }

  /** Builds a report record for one filled marks row. */
  private Map<String, Object> studentReportCardRecord(
      Row row,
      Row header,
      DataFormatter formatter,
      MarksColumns columns,
      List<Integer> subjectColumns,
      Map<Integer, Double> maximumMarks,
      Map<String, Object> student,
      Integer academicYearId,
      int rowNumber) {
    SubjectMarks subjectMarks = parseSubjectMarks(
        row, header, formatter, subjectColumns, maximumMarks, rowNumber);
    double percentage = subjectMarks.total() == 0
        ? 0
        : Math.round(subjectMarks.obtained() / subjectMarks.total() * 10000.0) / 100.0;
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("totalMarks", subjectMarks.total());
    summary.put("totalObtained", subjectMarks.obtained());
    summary.put("percentage", percentage);
    summary.put("overallGrade", grade(percentage));
    summary.put("rank", columns.rank() == null ? "" : cell(row, columns.rank(), formatter));
    Map<String, Object> report = new LinkedHashMap<>();
    report.put("academicYear", academicYearId);
    report.put("termName", "Term Report");
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("student", student);
    data.put("marks", subjectMarks.marks());
    data.put("summary", summary);
    data.put("report", report);
    data.put("school", Map.of());
    return data;
  }

  /** Parses marks, absences, and per-subject grades while accumulating totals. */
  private SubjectMarks parseSubjectMarks(
      Row row,
      Row header,
      DataFormatter formatter,
      List<Integer> subjectColumns,
      Map<Integer, Double> maximumMarks,
      int rowNumber) {
    List<Map<String, Object>> marks = new ArrayList<>();
    double total = 0;
    double obtained = 0;
    for (int index = 0; index < subjectColumns.size(); index++) {
      int column = subjectColumns.get(index);
      String subject = cell(header, column, formatter);
      String raw = cell(row, column, formatter);
      double maximum = maximumMarks.get(column);
      Map<String, Object> mark = subjectMark(subject, raw, maximum, index + 1, rowNumber);
      if (!raw.isBlank()) {
        total += maximum;
        if (!isAbsentMark(raw)) obtained += Double.parseDouble(raw);
      }
      marks.add(mark);
    }
    return new SubjectMarks(marks, total, obtained);
  }

  /** Creates one subject cell response and applies the existing numeric and absence rules. */
  private Map<String, Object> subjectMark(
      String subject, String raw, double maximum, int serialNumber, int rowNumber) {
    Map<String, Object> mark = new LinkedHashMap<>();
    mark.put("serialNo", serialNumber);
    mark.put("subject", subject);
    mark.put("total", maximum);
    if (raw.isBlank()) {
      mark.put("obtained", "-");
      mark.put("grade", "-");
      mark.put("remark", "-");
      return mark;
    }
    if (isAbsentMark(raw)) {
      mark.put("obtained", "AB");
      mark.put("grade", "AB");
      mark.put("remark", "Absent");
      return mark;
    }
    double value;
    try {
      value = Double.parseDouble(raw);
    } catch (Exception ex) {
      throw new IllegalArgumentException(
          "Row " + rowNumber + ", " + subject + ": value is not a number (use AB for absent)");
    }
    if (value < 0 || value > maximum) {
      throw new IllegalArgumentException(
          "Row " + rowNumber + ", " + subject + ": marks must be between 0 and " + maximum);
    }
    String grade = grade(value / maximum * 100);
    mark.put("obtained", value);
    mark.put("grade", grade);
    mark.put("remark", remark(grade));
    return mark;
  }

  private boolean isAbsentMark(String value) {
    return Set.of("AB", "ABS", "ABSENT", "A").contains(value.toUpperCase(java.util.Locale.ROOT));
  }

  private record MarksColumns(Integer id, Integer name, Integer attendance, Integer rank) {}

  private record SubjectMarks(List<Map<String, Object>> marks, double total, double obtained) {}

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

  private record ExcelMarks(List<Map<String, Object>> records, int skipped) {
  }

  private Map<String, Integer> headers(Row row, DataFormatter formatter) {
    Map<String, Integer> result = new HashMap<>();
    for (int c = 0; c < row.getLastCellNum(); c++)
      result.put(
          cell(row, c, formatter).replaceAll("[^A-Za-z0-9]", "").toLowerCase(java.util.Locale.ROOT),
          c);
    return result;
  }

  private String cell(Row row, Integer index, DataFormatter formatter) {
    if (index == null)
      return "";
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

  private ReportCardConfigurationResponseDto mapConfig(ReportCardConfiguration config) {
    return new ReportCardConfigurationResponseDto(
        config.getId(), config.getOrganizationId(), config.getAcademicYearId(),
        config.getTemplateId(), config.getStandardId(),
        config.getConfigData() == null ? Map.of() : config.getConfigData(),
        config.isPublished(), config.getCreatedBy(), config.getUpdatedBy(),
        config.getCreatedAt(), config.getUpdatedAt());
  }

  private GeneratedDocumentResponseDto mapDocument(GeneratedDocument document) {
    return new GeneratedDocumentResponseDto(
        document.getId(), document.getOrganizationId(), document.getAcademicYearId(),
        jsonObject(document.getPdfOptions()), jsonObject(document.getRequestPayload()),
        document.getTemplateId(), document.getTemplateType(), document.getFilename(),
        document.getFilePath(), document.getPublicUrl(), document.getFileSize(),
        document.getStatus(), document.getErrorMessage(), document.getGeneratedBy(),
        jsonObject(document.getDataJson()), jsonObject(document.getMetadata()),
        document.getBulk(), document.getLocked(), document.getPublished(), document.getBulkCount(),
        document.getBulkRequestId(), document.getCreatedAt(), document.getUpdatedAt(),
        document.getReferenceId());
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
    String design = loadIdCardDesign(idCardDesignName(templateName));
    StringBuilder styles = idCardStyles(design);
    String body = idCardBody(design);
    Map<String, Object> school = schoolData(user);
    Map<String, Object> report = idCardReport(standard);
    Map<String, Object> signatures = idCardSignatures(user);
    StringBuilder cards = new StringBuilder();
    for (Map<String, Object> student : students)
      cards.append(renderIdCard(body, school, student, report, signatures));
    return "<!doctype html><html><head><meta charset='utf-8'><style>"
        + styles
        + "@page{size:A4;margin:10mm}.id-card-page{page-break-after:always;break-after:page}"
        + ".id-card-page:last-child{page-break-after:auto;break-after:auto}</style></head><body>"
        + cards
        + "</body></html>";
  }

  private String idCardDesignName(String templateName) {
    String designName = templateName == null || templateName.isBlank()
        ? "school_id_card"
        : templateName.substring(templateName.lastIndexOf('/') + 1);
    designName = designName.replaceFirst("\\.html$", "");
    if (!designName.matches("[A-Za-z0-9_-]+"))
      throw new ResponseStatusException(BAD_REQUEST, "Invalid ID card template name");
    return designName;
  }

  private String loadIdCardDesign(String designName) {
    try {
      return new String(
          new ClassPathResource("templates/id_card/" + designName + ".html")
              .getInputStream()
              .readAllBytes(),
          StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new ResponseStatusException(NOT_FOUND, "ID card template not found");
    }
  }

  /** Extracts all embedded style blocks because school templates may define more than one. */
  private StringBuilder idCardStyles(String design) {
    StringBuilder styles = new StringBuilder();
    Matcher styleMatcher = Pattern.compile("(?is)<style[^>]*>(.*?)</style>").matcher(design);
    while (styleMatcher.find()) styles.append(styleMatcher.group(1)).append('\n');
    return styles;
  }

  private String idCardBody(String design) {
    Matcher bodyMatcher = Pattern.compile("(?is)<body[^>]*>(.*?)</body>").matcher(design);
    if (!bodyMatcher.find())
      throw new ResponseStatusException(BAD_REQUEST, "ID card template has no body");
    return bodyMatcher.group(1);
  }

  private Map<String, Object> idCardReport(com.ellifo.backend.entity.Standard standard) {
    Map<String, Object> report = new LinkedHashMap<>();
    report.put(
        "academicYear",
        standard.getAcademicYear() == null ? "" : standard.getAcademicYear().getName());
    return report;
  }

  private Map<String, Object> idCardSignatures(User user) {
    Map<String, Object> signatures = new LinkedHashMap<>();
    signatures.put("principal", user.getOrganization().getPrincipalSignatureUrl());
    return signatures;
  }

  private String renderIdCard(
      String body,
      Map<String, Object> school,
      Map<String, Object> student,
      Map<String, Object> report,
      Map<String, Object> signatures) {
    Map<String, Object> context = new LinkedHashMap<>();
    context.put("school", school);
    context.put("student", student);
    context.put("report", report);
    context.put("signatures", signatures);
    context.put("qrCodeDataUrl", "");
    try {
      Template compiled = handlebars.compileInline(body);
      return "<section class='id-card-page'>" + compiled.apply(context) + "</section>";
    } catch (IOException exception) {
      throw new ResponseStatusException(
          BAD_REQUEST, "Could not render the selected ID card template");
    }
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

  private String joinNameParts(Object first, Object middle, Object last) {
    return java.util.stream.Stream.of(first, middle, last)
        .map(value -> java.util.Objects.toString(value, ""))
        .filter(value -> !value.isBlank())
        .collect(java.util.stream.Collectors.joining(" "));
  }


  private Integer parseInteger(Object value) {
    if (value instanceof Number number)
      return number.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      return null;
    }
  }
}
