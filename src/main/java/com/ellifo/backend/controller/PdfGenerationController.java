package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.PdfGenerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
@RequestMapping("/pdf-generation")
public class PdfGenerationController {
    private static final MediaType PDF = MediaType.APPLICATION_PDF;
    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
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
    public ApiResponseDto<?> reportCardConfig(@RequestParam Integer templateId, @RequestParam Integer standardId) {
        return pdfGenerationService.reportCardConfig(templateId, standardId);
    }

    @PutMapping("/report-card/config")
    public ApiResponseDto<?> saveReportCardConfig(@RequestBody Map<String, Object> request) {
        return pdfGenerationService.saveReportCardConfig(request);
    }

    @GetMapping("/report-card/students")
    public ApiResponseDto<?> reportCardStudents(@RequestParam Integer templateId, @RequestParam Integer standardId) {
        return pdfGenerationService.reportCardStudents(templateId, standardId);
    }

    @PostMapping("/report-card/publish")
    public ApiResponseDto<?> publishReportCards(@RequestBody Map<String, Object> request) {
        return pdfGenerationService.publishReportCards(request);
    }

    @PostMapping("/report-card/download-combined")
    public ResponseEntity<byte[]> downloadCombinedReportCards(@RequestBody Map<String, Object> request) {
        Integer templateId = integer(request.get("templateId")), standardId = integer(request.get("standardId"));
        return file(pdfGenerationService.downloadCombinedReportCards(templateId, standardId), PDF,
                "report_cards_class_" + standardId + ".pdf");
    }

    @PostMapping("/documents/download-combined")
    public ResponseEntity<byte[]> downloadCombinedDocuments(@RequestBody Map<String, Object> request) {
        String type = request.get("templateType") == null ? null : request.get("templateType").toString();
        Integer templateId = integer(request.get("templateId"));
        List<Integer> studentIds = request.get("studentIds") instanceof List<?> ids
                ? ids.stream().map(this::integer).filter(java.util.Objects::nonNull).distinct().toList()
                : List.of();
        String filename = (type == null ? "documents" : type.toLowerCase(java.util.Locale.ROOT)) + "_class_"
                + (request.get("standardId") == null ? "students" : request.get("standardId")) + ".pdf";
        return file(pdfGenerationService.downloadCombinedStudentDocuments(type, templateId, studentIds), PDF, filename);
    }

    @PostMapping(value = "/bulk/generateTemplateWise", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponseDto<?> generateBulkTemplateWise(@RequestParam("file") MultipartFile file,
            @RequestParam String templateName, @RequestParam String templateType, Authentication authentication) {
        try {
            return pdfGenerationService.startTemplateWiseBulk(userId(authentication), file.getBytes(), templateName,
                    templateType);
        } catch (java.io.IOException exception) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Could not read uploaded Excel file");
        }
    }

    @PostMapping("/bulk/generate-by-provider")
    public ApiResponseDto<?> generateBulkByProvider(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return pdfGenerationService.startProviderBulk(userId(authentication), request);
    }

    @GetMapping("/report-card-excel/template")
    public ResponseEntity<byte[]> downloadMarksSheet(@RequestParam Integer standardId) {
        return file(pdfGenerationService.downloadMarksSheet(standardId), XLSX, "marks_class_" + standardId + ".xlsx");
    }

    @PostMapping(value = "/bulk/generate-from-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponseDto<?> generateBulkFromExcel(@RequestParam("file") MultipartFile file,
            @RequestParam Integer templateId, @RequestParam String templateType,
            @RequestParam Integer standardId, @RequestParam(required = false) String staff,
            Authentication authentication) {
        try {
            Map<String, Object> staffMap = staff == null || staff.isBlank() ? Map.of()
                    : new com.fasterxml.jackson.databind.ObjectMapper().readValue(staff,
                            new com.fasterxml.jackson.core.type.TypeReference<>() {
                            });
            return pdfGenerationService.startReportCardExcelBulk(userId(authentication), file.getBytes(), templateId,
                    templateType, standardId, staffMap);
        } catch (java.io.IOException exception) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Could not read uploaded report card sheet or staff data");
        }
    }

    @PostMapping("/generate-single")
    public ApiResponseDto<Map<String, Object>> generateSingle(@RequestBody Map<String, Object> request) {
        return pdfGenerationService.generateTemplate(request);
    }

    @PostMapping("/generate-single-server")
    public ApiResponseDto<Map<String, Object>> generateSingleServer(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return pdfGenerationService.generateSingleIdCard(userId(authentication), request);
    }

    @PostMapping("/id-cards/bulk")
    public ApiResponseDto<Map<String, Object>> generateClassIdCards(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return pdfGenerationService.generateClassIdCards(userId(authentication), request);
    }

    @PostMapping("/downloadsingleFile")
    public ResponseEntity<byte[]> downloadSingle(@RequestBody Map<String, Object> request) {
        return file(pdfGenerationService.downloadSingle(request), PDF, "document.pdf");
    }

    @PostMapping("/downloadBulkFile")
    public ResponseEntity<byte[]> downloadBulk(@RequestBody Map<String, Object> request) {
        return file(pdfGenerationService.downloadBulk(request), MediaType.APPLICATION_OCTET_STREAM, "documents.zip");
    }

    @RequestMapping(value = "/toggle-lock", method = { RequestMethod.POST, RequestMethod.PUT })
    public ApiResponseDto<?> toggleLock(@RequestBody Map<String, Object> request) {
        return pdfGenerationService.toggleLock(request);
    }

    @PutMapping("/{id}/lock")
    public ApiResponseDto<?> lockById(@PathVariable Integer id,
            @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> request = body == null ? new java.util.LinkedHashMap<>()
                : new java.util.LinkedHashMap<>(body);
        request.put("id", id);
        return pdfGenerationService.toggleLock(request);
    }

    @RequestMapping(value = "/bulk-delete", method = { RequestMethod.POST, RequestMethod.DELETE })
    public ApiResponseDto<?> deleteBulk(@RequestBody Map<String, Object> request) {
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
        return ResponseEntity.ok().contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(bytes);
    }

    private Integer integer(Object value) {
        if (value instanceof Number number)
            return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

}
