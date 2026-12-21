package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StudentService;
import com.ellifo.backend.service.StudentImportExportService;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/students")
public class StudentController extends OrganizationScopedController {
    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private final StudentService studentService;
    private final StudentImportExportService importExportService;

    public StudentController(CurrentUserService currentUserService, StudentService studentService,
            StudentImportExportService importExportService) {
        super(currentUserService);
        this.studentService = studentService;
        this.importExportService = importExportService;
    }

    @GetMapping("/email/{email}")
    public ApiResponseDto<?> byEmail(Authentication authentication, @PathVariable String email) {
        return studentService.getByEmail(organizationId(authentication), email);
    }

    @GetMapping("/rollnumber/{rollNumber}")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    @RequiresPermission("VIEW_STUDENT")
    public ApiResponseDto<?> byRollNumber(Authentication authentication, @PathVariable String rollNumber) {
        return studentService.getByRollNumber(organizationId(authentication), rollNumber);
    }

    @GetMapping("/getStudentExcelTemplate")
    @RequiresPermission("ADD_STUDENT")
    public ResponseEntity<byte[]> downloadStudentTemplate(Authentication authentication) {
        return attachment(importExportService.templateForCurrentOrganization(), "student_template.xlsx");
    }

    @PostMapping(value = "/uploadStudentExcel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequiresPermission("ADD_STUDENT")
    public ApiResponseDto<?> uploadStudentExcel(Authentication authentication,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Integer standard_id) {
        Integer standardId = standard_id == null
                ? studentService.currentStandardId(organizationId(authentication))
                : standard_id;
        return ApiResponseDto.success("Student import completed",
                importExportService.importForCurrentOrganization(standardId, file));
    }

    @GetMapping("/organization/all")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    @RequiresPermission("VIEW_STUDENT")
    public ApiResponseDto<?> organizationAll(Authentication authentication) {
        return studentService.listByOrganization(organizationId(authentication));
    }

    @GetMapping("/organization/search")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    @RequiresPermission("VIEW_STUDENT")
    public ApiResponseDto<?> search(Authentication authentication, @RequestParam String query) {
        return studentService.search(organizationId(authentication), query);
    }

    @GetMapping("/organization/status/{status}")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    @RequiresPermission("VIEW_STUDENT")
    public ApiResponseDto<?> byStatus(Authentication authentication, @PathVariable String status) {
        return studentService.byStatus(organizationId(authentication), status);
    }

    @GetMapping("/organization/count/active")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    @RequiresPermission("VIEW_STUDENT")
    public ApiResponseDto<?> activeCount(Authentication authentication) {
        return studentService.activeCount(organizationId(authentication));
    }

    @PostMapping("/getStudentByClassid")
    public ApiResponseDto<?> listByStandard(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return studentService.listByStandard(organizationId(authentication), request);
    }

    @PostMapping("/move-class")
    @RequiresPermission("EDIT_STUDENT")
    public ApiResponseDto<?> moveClass(Authentication authentication, @RequestBody Map<String, Object> request) {
        return studentService.moveClass(organizationId(authentication), number(request.get("student_id")),
                number(request.get("new_standard_id")));
    }

    @PostMapping("/move-class-bulk")
    @RequiresPermission("EDIT_STUDENT")
    public ApiResponseDto<?> moveClassBulk(Authentication authentication, @RequestBody Map<String, Object> request) {
        Object ids = request.get("student_ids");
        return studentService.moveClassBulk(organizationId(authentication), ids instanceof List<?> list ? list : null,
                number(request.get("new_standard_id")));
    }

    @GetMapping
    public ApiResponseDto<?> list(Authentication authentication) {
        return studentService.listByOrganization(organizationId(authentication));
    }

    @PostMapping
    @RequiresPermission("ADD_STUDENT")
    public ResponseEntity<ApiResponseDto<Map<String, Object>>> create(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return ResponseEntity.status(201).body(studentService.create(organizationId(authentication), request));
    }

    @PostMapping("/{id}/photo")
    @RequiresPermission("EDIT_STUDENT")
    public ApiResponseDto<?> uploadPhoto(Authentication authentication, @PathVariable Integer id,
            @RequestParam("file") MultipartFile file) {
        return studentService.uploadPhoto(organizationId(authentication), id, file);
    }

    @GetMapping("/{id}/photo/{filename}")
    public ResponseEntity<org.springframework.core.io.Resource> photo(Authentication authentication,
            @PathVariable Integer id, @PathVariable String filename) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(assetContentType(filename)))
                .body(studentService.photo(organizationId(authentication), id, filename));
    }

    @PutMapping("/{id}/mark-left")
    @RequiresPermission("EDIT_STUDENT")
    public ApiResponseDto<?> markLeft(Authentication authentication, @PathVariable Integer id,
            @RequestParam(required = false) String leavingDate, @RequestParam(required = false) String reason,
            @RequestBody(required = false) Map<String, Object> request) {
        Object rawDate = leavingDate != null ? leavingDate
                : request == null ? null
                        : request.getOrDefault("leaving_date", request.get("leavingDate"));
        if (rawDate == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "A valid leaving date is required");
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(rawDate.toString().substring(0, 10));
        } catch (RuntimeException exception) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "A valid leaving date is required");
        }
        String why = reason != null ? reason
                : request == null ? null
                        : String.valueOf(request.getOrDefault("reason", request.get("leaving_reason")));
        return studentService.markLeft(organizationId(authentication), id, parsed, why);
    }

    @PutMapping("/{id}")
    @RequiresPermission("EDIT_STUDENT")
    public ApiResponseDto<?> update(Authentication authentication, @PathVariable Integer id,
            @RequestBody Map<String, Object> request) {
        return studentService.update(organizationId(authentication), id, request);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("DELETE_STUDENT")
    public ApiResponseDto<?> delete(Authentication authentication, @PathVariable Integer id) {
        return studentService.delete(organizationId(authentication), id);
    }

    @GetMapping("/{id}")
    public ApiResponseDto<?> get(Authentication authentication, @PathVariable Integer id) {
        return studentService.getById(organizationId(authentication), id);
    }

    @GetMapping("/import-export/template/{standardId}")
    @RequiresPermission("ADD_STUDENT")
    public ResponseEntity<byte[]> downloadTemplate(@PathVariable Integer standardId) {
        return attachment(importExportService.templateForCurrentOrganization(standardId),
                "student_template_" + standardId + ".xlsx");
    }

    @GetMapping("/import-export/export/{standardId}")
    @RequiresPermission("VIEW_STUDENT")
    public ResponseEntity<byte[]> exportStudents(@PathVariable Integer standardId) {
        return attachment(importExportService.exportForCurrentOrganization(standardId),
                "students_export_" + standardId + ".xlsx");
    }

    @PostMapping(value = "/import-export/import/{standardId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequiresPermission("ADD_STUDENT")
    public ApiResponseDto<?> importStudents(@PathVariable Integer standardId,
            @RequestParam("file") MultipartFile file) {
        return ApiResponseDto.success("Student import completed",
                importExportService.importForCurrentOrganization(standardId, file));
    }

    @PostMapping(value = "/import-export/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequiresPermission("ADD_STUDENT")
    public ApiResponseDto<?> previewImport(@RequestParam("file") MultipartFile file) {
        return ApiResponseDto.success("Import preview loaded", importExportService.previewForCurrentOrganization(file));
    }

    @PostMapping("/import-export/import-mapped")
    @RequiresPermission("ADD_STUDENT")
    public ApiResponseDto<?> importMapped(@RequestBody Map<String, Object> request) {
        Integer standardId = number(request.get("standard_id"));
        Object rows = request.get("rows");
        if (!(rows instanceof List<?> rowList))
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "rows must be a list");
        return ApiResponseDto.success("Student import completed",
                importExportService.importMappedForCurrentOrganization(standardId, rowList));
    }

    private ResponseEntity<byte[]> attachment(byte[] bytes, String filename) {
        return ResponseEntity.ok().contentType(XLSX_MEDIA_TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(bytes);
    }

    private Integer number(Object value) {
        if (value instanceof Number number)
            return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String assetContentType(String filename) {
        String lower = filename.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".png"))
            return "image/png";
        if (lower.endsWith(".webp"))
            return "image/webp";
        return "image/jpeg";
    }
}
