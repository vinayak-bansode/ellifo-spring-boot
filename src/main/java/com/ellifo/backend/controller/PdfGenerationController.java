package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.PdfGenerationService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
@RequestMapping("/pdf-generation")
public class PdfGenerationController {
  private static final MediaType PDF = MediaType.APPLICATION_PDF;
  private static final MediaType XLSX = MediaType
      .parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
  private final PdfGenerationService pdfGenerationService;

  @GetMapping("/organization/documents")
  public ApiResponseDto<?> documents() {
    return pdfGenerationService.documents();
  }

  @GetMapping("/statistics")
  public ApiResponseDto<?> statistics() {
    return pdfGenerationService.statistics();
  }

  @GetMapping("/type/{type}")
  public ApiResponseDto<?> byType(@PathVariable String type) {
    return pdfGenerationService.documentsByType(type);
  }

  @GetMapping("/bulk/status/{bulkRequestId}")
  public ApiResponseDto<?> bulkStatus(@PathVariable String bulkRequestId) {
    return pdfGenerationService.bulkStatus(bulkRequestId);
  }

  @GetMapping("/report-card/configs")
  public ApiResponseDto<?> reportCardConfigs() {
    return pdfGenerationService.reportCardConfigs();
  }

  @GetMapping("/report-card/config")
  public ApiResponseDto<?> reportCardConfig(
      @RequestParam Integer templateId, @RequestParam Integer standardId) {
    return pdfGenerationService.reportCardConfig(templateId, standardId);
  }

  @PutMapping("/report-card/config")
  public ApiResponseDto<?> saveReportCardConfig(@jakarta.validation.Valid @RequestBody ReportCardConfigRequestDto request) {
    return pdfGenerationService.saveReportCardConfig(request);
  }

  @GetMapping("/report-card/students")
  public ApiResponseDto<?> reportCardStudents(
      @RequestParam Integer templateId, @RequestParam Integer standardId) {
    return pdfGenerationService.reportCardStudents(templateId, standardId);
  }

  @PostMapping("/report-card/publish")
  public ApiResponseDto<?> publishReportCards(@jakarta.validation.Valid @RequestBody ReportCardPublishRequestDto request) {
    return pdfGenerationService.publishReportCards(request);
  }

  @PostMapping("/report-card/download-combined")
  public ResponseEntity<byte[]> downloadCombinedReportCards(
      @jakarta.validation.Valid @RequestBody ReportCardPublishRequestDto request) {
    Integer templateId = request.templateId(), standardId = request.standardId();
    return file(
        pdfGenerationService.downloadCombinedReportCards(templateId, standardId),
        PDF,
        "report_cards_class_" + standardId + ".pdf");
  }

  @GetMapping("/documents/students")
  public ApiResponseDto<?> studentDocuments(@RequestParam Integer templateId, @RequestParam Integer standardId) {
    return pdfGenerationService.studentDocumentStatuses(templateId, standardId);
  }

  @PostMapping("/documents/publish")
  public ApiResponseDto<?> publishStudentDocuments(@jakarta.validation.Valid @RequestBody com.ellifo.backend.dto.ReportCardPublishRequestDto request) {
    return pdfGenerationService.publishStudentDocuments(request);
  }

  @PostMapping("/documents/download-combined")
  public ResponseEntity<byte[]> downloadCombinedDocuments(
      @jakarta.validation.Valid @RequestBody CombinedDocumentDownloadRequestDto request) {
    String type = request.templateType();
    Integer templateId = request.templateId();
    List<Integer> studentIds = request.studentIds() == null ? List.of()
        : request.studentIds().stream().distinct().toList();
    String filename = (type == null ? "documents" : type.toLowerCase(java.util.Locale.ROOT))
        + "_class_"
        + (request.standardId() == null ? "students" : request.standardId())
        + ".pdf";
    return file(
        pdfGenerationService.downloadCombinedStudentDocuments(type, templateId, studentIds),
        PDF,
        filename);
  }

  @PostMapping(value = "/bulk/generateTemplateWise", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<?> generateBulkTemplateWise(
      @RequestParam("file") MultipartFile file,
      @RequestParam String templateName,
      @RequestParam String templateType,
      Authentication authentication) {
    try {
      return pdfGenerationService.startTemplateWiseBulk(
          userId(authentication), file.getBytes(), templateName, templateType);
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "Could not read uploaded Excel file");
    }
  }

  @PostMapping("/bulk/generate-by-provider")
  public ApiResponseDto<?> generateBulkByProvider(
      Authentication authentication, @jakarta.validation.Valid @RequestBody PdfTemplateRequestDto request) {
    return pdfGenerationService.startProviderBulk(userId(authentication), request);
  }

  @GetMapping("/report-card-excel/template")
  public ResponseEntity<byte[]> downloadMarksSheet(@RequestParam Integer standardId) {
    return file(
        pdfGenerationService.downloadMarksSheet(standardId),
        XLSX,
        "marks_class_" + standardId + ".xlsx");
  }

  @PostMapping(value = "/bulk/generate-from-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<?> generateBulkFromExcel(
      @RequestParam("file") MultipartFile file,
      @RequestParam Integer templateId,
      @RequestParam String templateType,
      @RequestParam Integer standardId,
      @RequestParam(required = false) String staff,
      Authentication authentication) {
    try {
      Map<String, Object> staffMap = staff == null || staff.isBlank()
          ? Map.of()
          : new com.fasterxml.jackson.databind.ObjectMapper()
              .readValue(staff, new com.fasterxml.jackson.core.type.TypeReference<>() {
              });
      return pdfGenerationService.startReportCardExcelBulk(
          userId(authentication), file.getBytes(), templateId, templateType, standardId, staffMap);
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST,
          "Could not read uploaded report card sheet or staff data");
    }
  }

  @PostMapping("/generate-single")
  public ApiResponseDto<?> generateSingle(
      @jakarta.validation.Valid @RequestBody PdfTemplateRequestDto request) {
    return pdfGenerationService.generateTemplate(request);
  }

  @PostMapping("/generate-single-server")
  public ApiResponseDto<?> generateSingleServer(
      Authentication authentication, @jakarta.validation.Valid @RequestBody PdfTemplateRequestDto request) {
    return pdfGenerationService.generateSingleIdCard(userId(authentication), request);
  }

  @PostMapping(value = "/generate-single-server", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<?> generateSingleServerFromExcel(
      Authentication authentication,
      @RequestParam("file") MultipartFile file,
      @RequestParam Integer templateId,
      @RequestParam String templateType,
      @RequestParam Integer standardId,
      @RequestParam Integer studentId,
      @RequestParam(required = false) Integer classTeacherId,
      @RequestParam(required = false) Integer principalId,
      @RequestParam(required = false) String staff) {
    try {
      Map<String, Object> staffMap = staff == null || staff.isBlank()
          ? new java.util.LinkedHashMap<>()
          : new com.fasterxml.jackson.databind.ObjectMapper()
              .readValue(staff, new com.fasterxml.jackson.core.type.TypeReference<>() {});
      if (classTeacherId != null) staffMap.put("classTeacher", classTeacherId);
      if (principalId != null) staffMap.put("principal", principalId);
      return pdfGenerationService.generateSingleReportCardFromExcel(
          userId(authentication), file.getBytes(), templateId, templateType, standardId, studentId, staffMap);
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST,
          "Could not read uploaded report card sheet or staff data");
    }
  }

  @PostMapping("/id-cards/bulk")
  public ApiResponseDto<Map<String, Object>> generateClassIdCards(
      Authentication authentication, @jakarta.validation.Valid @RequestBody PdfTemplateRequestDto request) {
    return pdfGenerationService.generateClassIdCards(userId(authentication), request);
  }

  @PostMapping("/downloadsingleFile")
  public ResponseEntity<byte[]> downloadSingle(@jakarta.validation.Valid @RequestBody FileKeyRequestDto request) {
    return file(pdfGenerationService.downloadSingle(java.util.Collections.singletonMap("key", request.key())), PDF,
        "document.pdf");
  }

  @PostMapping("/downloadBulkFile")
  public ResponseEntity<byte[]> downloadBulk(@jakarta.validation.Valid @RequestBody FileKeyRequestDto request) {
    return file(
        pdfGenerationService.downloadBulk(java.util.Collections.singletonMap("bulkRequestId", request.bulkRequestId())),
        MediaType.APPLICATION_OCTET_STREAM,
        "documents.zip");
  }

  @RequestMapping(value = "/toggle-lock", method = { RequestMethod.POST, RequestMethod.PUT })
  public ApiResponseDto<?> toggleLock(@jakarta.validation.Valid @RequestBody DocumentLockRequestDto request) {
    return pdfGenerationService.toggleLock(request);
  }

  @PutMapping("/{id}/lock")
  public ApiResponseDto<?> lockById(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody(required = false) DocumentLockRequestDto body) {
    return pdfGenerationService.toggleLock(
        new DocumentLockRequestDto(id, null, null, body == null ? null : body.locked()));
  }

  @RequestMapping(value = "/bulk-delete", method = { RequestMethod.POST, RequestMethod.DELETE })
  public ApiResponseDto<?> deleteBulk(@jakarta.validation.Valid @RequestBody BulkDocumentDeleteRequestDto request) {
    return pdfGenerationService.deleteBulk(request);
  }

  @DeleteMapping("/{id}")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return pdfGenerationService.deleteDocument(id);
  }

  private Integer userId(Authentication authentication) {
    return Integer.valueOf(authentication.getName());
  }

  private ResponseEntity<byte[]> file(byte[] bytes, MediaType type, String filename) {
    return ResponseEntity.ok()
        .contentType(type)
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .body(bytes);
  }
}
