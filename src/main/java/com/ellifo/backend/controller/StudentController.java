package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.*;
import com.ellifo.backend.security.PermissionEvaluator;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;

@Controller
@Validated
@RequestMapping("/students")
public class StudentController extends OrganizationScopedController {
  private static final MediaType XLSX_MEDIA_TYPE =
      MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
  private final StudentService studentService;
  private final StudentImportExportService importExportService;
  private final StandardService standardService;
  private final PermissionEvaluator permissionEvaluator;

  public StudentController(
      CurrentUserService currentUserService,
      StudentService studentService,
      StudentImportExportService importExportService,
      StandardService standardService,
      PermissionEvaluator permissionEvaluator) {
    super(currentUserService);
    this.studentService = studentService;
    this.importExportService = importExportService;
    this.standardService = standardService;
    this.permissionEvaluator = permissionEvaluator;
  }

  public String studentsPage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    model.addAttribute("pageTitle", "Students Directory");
    model.addAttribute("pageSubtitle", "Manage students, admissions, and class transfers");
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    model.addAttribute("classes", classes);
    model.addAttribute("students", studentService.listByOrganization(organizationId(authentication), authentication, null, null, null, null, null).data());
    model.addAttribute("canViewStudents", permissionEvaluator.allows(authentication, "VIEW_STUDENT", true));
    model.addAttribute("canAddStudent", permissionEvaluator.allows(authentication, "ADD_STUDENT", true));
    model.addAttribute("canEditStudent", permissionEvaluator.allows(authentication, "EDIT_STUDENT", true));
    model.addAttribute("canDeleteStudent", permissionEvaluator.allows(authentication, "DELETE_STUDENT", false));
    model.addAttribute("canImportStudents", permissionEvaluator.allows(authentication, "ADD_STUDENT", false));
    model.addAttribute("canExportStudents", permissionEvaluator.allows(authentication, "VIEW_STUDENT", true));
    model.addAttribute("canMoveStudents", permissionEvaluator.allows(authentication, "EDIT_STUDENT", false));
    model.addAttribute("canManageElectives", permissionEvaluator.allows(authentication, "EDIT_SUBJECT", false));
    return "product/students/students";
  }

  public String newStudentPage(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    populateStudentFormModel(authentication, model, null, false);
    return "product/students/student-form";
  }

  public String editStudentPage(
      Authentication authentication, @PathVariable Integer id, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    StudentResponseDto student = studentService.getById(organizationId(authentication), id, authentication).data();
    populateStudentFormModel(authentication, model, student, true);
    return "product/students/student-form";
  }

  public String studentDetailsPage(
      Authentication authentication, @PathVariable Integer id, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    StudentResponseDto student = studentService.getById(organizationId(authentication), id, authentication).data();
    model.addAttribute("student", student);
    model.addAttribute("canEditStudent", permissionEvaluator.allows(authentication, "EDIT_STUDENT", true));
    model.addAttribute("extraFields", student == null || student.extraData() == null
        ? Map.of()
        : student.extraData());
    model.addAttribute("pageTitle", "Student Profile");
    model.addAttribute("pageSubtitle", "Student record and enrollment details");
    model.addAttribute("breadcrumbCurrent",
        (student.firstName() == null ? "" : student.firstName())
            + (student.lastName() == null ? "" : " " + student.lastName()));
    model.addAttribute("breadcrumbMiddle", null);
    return "product/students/student-details";
  }

  private void populateStudentFormModel(
      Authentication authentication, Model model, StudentResponseDto student, boolean editing) {
    model.addAttribute("classes", standardService.listForUser(Integer.valueOf(authentication.getName())).data());
    model.addAttribute("student", student);
    model.addAttribute("extraFields", student == null || student.extraData() == null
        ? Map.of()
        : student.extraData());
    model.addAttribute("today", java.time.LocalDate.now());
    model.addAttribute("defaultDob", java.time.LocalDate.now().minusYears(10));
    model.addAttribute("sessionStartYear", java.time.LocalDate.now().getYear());
    model.addAttribute("sessionEndYear", java.time.LocalDate.now().getYear() + 1);
    model.addAttribute("editing", editing);
    model.addAttribute("pageTitle", editing ? "Edit Student" : "Add Student");
    model.addAttribute("pageSubtitle", editing ? "Update the student record" : "Create a complete student profile");
    model.addAttribute("breadcrumbCurrent", editing ? "Edit student" : "Add student");
    model.addAttribute("breadcrumbMiddle", editing
        ? (student.firstName() == null ? "" : student.firstName())
            + (student.lastName() == null ? "" : " " + student.lastName())
        : null);
    model.addAttribute("breadcrumbMiddleUrl", editing ? "/students/" + student.id() + "/view" : null);
  }

  @GetMapping(value = "/list", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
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

  /** Keeps Flutter's GET /students contract alongside the HTML directory route. */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<?> listRoot(
      Authentication authentication,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer limit,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String sortBy,
      @RequestParam(required = false) String sortOrder) {
    return studentService.listByOrganization(
        organizationId(authentication), authentication, page, limit, search, sortBy, sortOrder);
  }

  @GetMapping(value = "/email/{email}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<?> byEmail(Authentication authentication, @PathVariable String email) {
    return studentService.getByEmail(organizationId(authentication), email);
  }

  @GetMapping(value = {"/rollnumber/{rollNumber}", "/rollNumber/{rollNumber}"}, produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> byRollNumber(
      Authentication authentication, @PathVariable String rollNumber) {
    return studentService.getByRollNumber(organizationId(authentication), rollNumber);
  }

  @GetMapping("/getStudentExcelTemplate")
  @ResponseBody
  @RequiresPermission("ADD_STUDENT")
  public ResponseEntity<byte[]> downloadStudentTemplate(Authentication authentication) {
    return attachment(
        importExportService.templateForCurrentOrganization(), "student_template.xlsx");
  }

  @PostMapping(value = "/uploadStudentExcel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> uploadStudentExcel(
      Authentication authentication,
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) Integer standard_id) {
    Integer standardId =
        standard_id == null
            ? studentService.currentStandardId(organizationId(authentication))
            : standard_id;
    studentService.requireStandardAddScope(standardId);
    return ApiResponseDto.success(
        "Student import completed",
        importExportService.importForCurrentOrganization(standardId, file));
  }

  @GetMapping(value = "/organization/all", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> organizationAll(Authentication authentication) {
    return studentService.listByOrganization(
        organizationId(authentication), authentication, null, null, null, null, null);
  }

  @GetMapping(value = "/organization/search", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> search(Authentication authentication, @NotBlank @RequestParam String query) {
    return studentService.search(organizationId(authentication), query);
  }

  @GetMapping(value = "/organization/status/{status}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> byStatus(Authentication authentication, @PathVariable String status) {
    return studentService.byStatus(organizationId(authentication), status);
  }

  @GetMapping(value = "/organization/count/active", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission("VIEW_STUDENT")
  public ApiResponseDto<?> activeCount(Authentication authentication) {
    return studentService.activeCount(organizationId(authentication));
  }

  @PostMapping(value = "/getStudentByClassid", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public ApiResponseDto<?> listByStandard(
      Authentication authentication, @Valid @RequestBody StudentStandardQueryDto request) {
    return studentService.listByStandard(organizationId(authentication), authentication, request);
  }

  @PostMapping(value = "/move-class", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<StudentMoveResponseDto> moveClass(
      Authentication authentication, @Valid @RequestBody StudentMoveRequestDto request) {
    return studentService.moveClass(
        organizationId(authentication),
        request.getStudentId(), request.getNewStandardId());
  }

  @PostMapping(value = "/move-class-bulk", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<BulkStudentMoveResponseDto> moveClassBulk(
      Authentication authentication, @Valid @RequestBody StudentBulkMoveRequestDto request) {
    return studentService.moveClassBulk(
        organizationId(authentication),
        request.getStudentIds(), request.getNewStandardId());
  }

  @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission(value = "ADD_STUDENT", allowScoped = true)
  public ResponseEntity<ApiResponseDto<StudentResponseDto>> create(
      Authentication authentication,
      @org.springframework.validation.annotation.Validated(ValidationGroups.Create.class)
      @RequestBody StudentRequestDto request) {
    return ResponseEntity.status(201)
        .body(studentService.create(organizationId(authentication), request));
  }

  @PostMapping(value = "/{id}/photo", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("EDIT_STUDENT")
  public ApiResponseDto<?> uploadPhoto(
      Authentication authentication,
      @PathVariable Integer id,
      @RequestParam("file") MultipartFile file) {
    return studentService.uploadPhoto(organizationId(authentication), id, file, authentication);
  }

  @GetMapping("/{id}/photo/{filename}")
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public ResponseEntity<org.springframework.core.io.Resource> photo(
      Authentication authentication, @PathVariable Integer id, @PathVariable String filename) {
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(assetContentType(filename)))
        .body(studentService.photo(organizationId(authentication), id, filename, authentication));
  }

  @PutMapping(value = "/{id}/mark-left", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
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

  @PutMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission(value = "EDIT_STUDENT", allowScoped = true)
  public ApiResponseDto<?> update(
      Authentication authentication,
      @PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody StudentRequestDto request) {
    return studentService.update(organizationId(authentication), id, request, authentication);
  }

  @DeleteMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("DELETE_STUDENT")
  public ApiResponseDto<?> delete(Authentication authentication, @PathVariable Integer id) {
    return studentService.delete(organizationId(authentication), id);
  }

  @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ApiResponseDto<?> get(Authentication authentication, @PathVariable Integer id) {
    return studentService.getById(organizationId(authentication), id, authentication);
  }

  @GetMapping("/import-export/template/{standardId}")
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public ResponseEntity<byte[]> downloadTemplate(Authentication authentication, @PathVariable Integer standardId) {
    studentService.requireStandardViewScope(organizationId(authentication), standardId, authentication);
    return attachment(
        importExportService.templateForCurrentOrganization(standardId),
        "student_template_" + standardId + ".xlsx");
  }

  @GetMapping("/import-export/export/{standardId}")
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public ResponseEntity<byte[]> exportStudents(Authentication authentication, @PathVariable Integer standardId) {
    studentService.requireStandardViewScope(organizationId(authentication), standardId, authentication);
    return attachment(
        importExportService.exportForCurrentOrganization(standardId),
        "students_export_" + standardId + ".xlsx");
  }

  @PostMapping(
      value = "/import-export/import/{standardId}",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> importStudents(
      Authentication authentication, @PathVariable Integer standardId,
      @RequestParam("file") MultipartFile file) {
    studentService.requireStandardAddScope(standardId);
    return ApiResponseDto.success(
        "Student import completed",
        importExportService.importForCurrentOrganization(standardId, file));
  }

  @PostMapping(value = "/import-export/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> previewImport(@RequestParam("file") MultipartFile file) {
    return ApiResponseDto.success(
        "Import preview loaded", importExportService.previewForCurrentOrganization(file));
  }

  @PostMapping(value = "/import-export/import-mapped", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("ADD_STUDENT")
  public ApiResponseDto<?> importMapped(@jakarta.validation.Valid @RequestBody StudentMappedImportRequestDto request) {
    if (request.getRows() == null)
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "rows must be a list");
    studentService.requireStandardAddScope(request.getStandardId());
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
