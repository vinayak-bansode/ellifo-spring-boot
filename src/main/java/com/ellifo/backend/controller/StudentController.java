package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StudentRequestDto;
import com.ellifo.backend.dto.BulkStudentMoveResponseDto;
import com.ellifo.backend.dto.StudentMoveResponseDto;
import com.ellifo.backend.dto.StudentResponseDto;
import com.ellifo.backend.dto.StudentStandardQueryDto;
import com.ellifo.backend.dto.StudentMoveRequestDto;
import com.ellifo.backend.dto.StudentBulkMoveRequestDto;
import com.ellifo.backend.dto.StudentMarkLeftRequestDto;
import com.ellifo.backend.dto.StudentMappedImportRequestDto;
import com.ellifo.backend.dto.ValidationGroups;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StudentImportExportService;
import com.ellifo.backend.service.StudentService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;

@RestController
@Validated
@RequestMapping("/students")
public class StudentController extends OrganizationScopedController {
  private static final MediaType XLSX_MEDIA_TYPE =
      MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
  private final StudentService studentService;
  private final StudentImportExportService importExportService;

  public StudentController(
      CurrentUserService currentUserService,
      StudentService studentService,
      StudentImportExportService importExportService) {
    super(currentUserService);
    this.studentService = studentService;
    this.importExportService = importExportService;
  }

  @GetMapping("/email/{email}")
  public ApiResponseDto<?> byEmail(Authentication authentication, @PathVariable String email) {
    return studentService.getByEmail(organizationId(authentication), email);
  }

  @GetMapping({"/rollnumber/{rollNumber}", "/rollNumber/{rollNumber}"})
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> byRollNumber(
      Authentication authentication, @PathVariable String rollNumber) {
    return studentService.getByRollNumber(organizationId(authentication), rollNumber);
  }

  @GetMapping("/getStudentExcelTemplate")
  @RequiresPermission("ADD_STUDENT")
  public ResponseEntity<byte[]> downloadStudentTemplate(Authentication authentication) {
    return attachment(
        importExportService.templateForCurrentOrganization(), "student_template.xlsx");
  }

  @PostMapping(value = "/uploadStudentExcel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> uploadStudentExcel(
      Authentication authentication,
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) Integer standard_id) {
    Integer standardId =
        standard_id == null
            ? studentService.currentStandardId(organizationId(authentication))
            : standard_id;
    return ApiResponseDto.success(
        "Student import completed",
        importExportService.importForCurrentOrganization(standardId, file));
  }

  @GetMapping("/organization/all")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> organizationAll(Authentication authentication) {
    return studentService.listByOrganization(
        organizationId(authentication), authentication, null, null, null, null, null);
  }

  @GetMapping("/organization/search")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> search(Authentication authentication, @NotBlank @RequestParam String query) {
    return studentService.search(organizationId(authentication), query);
  }

  @GetMapping("/organization/status/{status}")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> byStatus(Authentication authentication, @PathVariable String status) {
    return studentService.byStatus(organizationId(authentication), status);
  }

  @GetMapping("/organization/count/active")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> activeCount(Authentication authentication) {
    return studentService.activeCount(organizationId(authentication));
  }

  @PostMapping("/getStudentByClassid")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  public ApiResponseDto<?> listByStandard(
      Authentication authentication, @Valid @RequestBody StudentStandardQueryDto request) {
    return studentService.listByStandard(organizationId(authentication), request);
  }

  @PostMapping("/move-class")
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<StudentMoveResponseDto> moveClass(
      Authentication authentication, @Valid @RequestBody StudentMoveRequestDto request) {
    return studentService.moveClass(
        organizationId(authentication),
        request.getStudentId(), request.getNewStandardId());
  }

  @PostMapping("/move-class-bulk")
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<BulkStudentMoveResponseDto> moveClassBulk(
      Authentication authentication, @Valid @RequestBody StudentBulkMoveRequestDto request) {
    return studentService.moveClassBulk(
        organizationId(authentication),
        request.getStudentIds(), request.getNewStandardId());
  }

  @GetMapping
  public ApiResponseDto<?> list(
      Authentication authentication,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer limit,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String sortBy,
      @RequestParam(required = false) String sortOrder) {
    return studentService.listByOrganization(
        organizationId(authentication), authentication, page, limit, search, sortBy, sortOrder);
  }

  @PostMapping
  @RequiresPermission(value = "ADD_STUDENT", allowScoped = true)
  public ResponseEntity<ApiResponseDto<StudentResponseDto>> create(
      Authentication authentication,
      @org.springframework.validation.annotation.Validated(ValidationGroups.Create.class)
      @RequestBody StudentRequestDto request) {
    return ResponseEntity.status(201)
        .body(studentService.create(organizationId(authentication), request));
  }

  @PostMapping("/{id}/photo")
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<?> uploadPhoto(
      Authentication authentication,
      @PathVariable Integer id,
      @RequestParam("file") MultipartFile file) {
    return studentService.uploadPhoto(organizationId(authentication), id, file);
  }

  @GetMapping("/{id}/photo/{filename}")
  public ResponseEntity<org.springframework.core.io.Resource> photo(
      Authentication authentication, @PathVariable Integer id, @PathVariable String filename) {
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(assetContentType(filename)))
        .body(studentService.photo(organizationId(authentication), id, filename));
  }

  @PutMapping("/{id}/mark-left")
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<?> markLeft(
      Authentication authentication,
      @PathVariable Integer id,
      @RequestParam(required = false) String leavingDate,
      @RequestParam(required = false) String reason,
      @jakarta.validation.Valid @RequestBody(required = false) StudentMarkLeftRequestDto request) {
    LocalDate parsedDate = request == null ? null : request.getLeavingDate();
    if (parsedDate == null && leavingDate != null) {
      try { parsedDate = LocalDate.parse(leavingDate.substring(0, 10)); }
      catch (RuntimeException ignored) { parsedDate = null; }
    }
    if (parsedDate == null)
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "A valid leaving date is required");
    String why = reason != null ? reason : request == null ? null
        : request.getReason() != null ? request.getReason() : request.getLeavingReason();
    return studentService.markLeft(organizationId(authentication), id, parsedDate, why);
  }

  @PutMapping("/{id}")
  @RequiresPermission(value = "EDIT_STUDENT", allowScoped = true)
  public ApiResponseDto<?> update(
      Authentication authentication,
      @PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody StudentRequestDto request) {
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
    return attachment(
        importExportService.templateForCurrentOrganization(standardId),
        "student_template_" + standardId + ".xlsx");
  }

  @GetMapping("/import-export/export/{standardId}")
  @RequiresPermission("VIEW_STUDENT")
  public ResponseEntity<byte[]> exportStudents(@PathVariable Integer standardId) {
    return attachment(
        importExportService.exportForCurrentOrganization(standardId),
        "students_export_" + standardId + ".xlsx");
  }

  @PostMapping(
      value = "/import-export/import/{standardId}",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> importStudents(
      @PathVariable Integer standardId, @RequestParam("file") MultipartFile file) {
    return ApiResponseDto.success(
        "Student import completed",
        importExportService.importForCurrentOrganization(standardId, file));
  }

  @PostMapping(value = "/import-export/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> previewImport(@RequestParam("file") MultipartFile file) {
    return ApiResponseDto.success(
        "Import preview loaded", importExportService.previewForCurrentOrganization(file));
  }

  @PostMapping("/import-export/import-mapped")
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> importMapped(@jakarta.validation.Valid @RequestBody StudentMappedImportRequestDto request) {
    if (request.getRows() == null)
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "rows must be a list");
    return ApiResponseDto.success(
        "Student import completed",
        importExportService.importMappedForCurrentOrganization(request.getStandardId(), request.getRows()));
  }

  private ResponseEntity<byte[]> attachment(byte[] bytes, String filename) {
    return ResponseEntity.ok()
        .contentType(XLSX_MEDIA_TYPE)
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .body(bytes);
  }

  private String assetContentType(String filename) {
    String lower = filename.toLowerCase(java.util.Locale.ROOT);
    if (lower.endsWith(".png")) return "image/png";
    if (lower.endsWith(".webp")) return "image/webp";
    return "image/jpeg";
  }
}
