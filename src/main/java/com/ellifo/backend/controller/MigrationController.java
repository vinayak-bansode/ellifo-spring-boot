package com.ellifo.backend.controller;

import static org.springframework.http.HttpStatus.CREATED;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.MigrationRequestDto;
import com.ellifo.backend.security.RequiresAllPermissions;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.MigrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/migration")
public class MigrationController {
  private final MigrationService migrationService;

  @GetMapping("/history")
  @RequiresPermission("VIEW_MIGRATION_HISTORY")
  public ApiResponseDto<?> history(
      @RequestParam(required = false) String type, @RequestParam(required = false) String status) {
    return migrationService.history(type, status);
  }

  @GetMapping("/{id}/status")
  @RequiresPermission("VIEW_MIGRATION_HISTORY")
  public ApiResponseDto<?> status(@PathVariable Integer id) {
    return migrationService.status(id);
  }

  @GetMapping("/{id}/report")
  @RequiresPermission("VIEW_MIGRATION_HISTORY")
  public ApiResponseDto<?> report(@PathVariable Integer id) {
    return migrationService.report(id);
  }

  @PostMapping("/{id}/rollback")
  @RequiresPermission("ROLLBACK_MIGRATION")
  public ApiResponseDto<?> rollback(@PathVariable Integer id) {
    return migrationService.rollback(id);
  }

  @GetMapping("/promotion-rules")
  @RequiresPermission("VIEW_MIGRATION_HISTORY")
  public ApiResponseDto<?> promotionRules(
      @RequestParam(required = false) Integer academic_year_id) {
    return migrationService.promotionRules(academic_year_id);
  }

  @PutMapping("/promotion-rules")
  @RequiresPermission("MANAGE_PROMOTION_RULES")
  public ApiResponseDto<?> updatePromotionRules(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.PromotionUpdate.class) @RequestBody MigrationRequestDto request) {
    return migrationService.updatePromotionRules(request.getRules());
  }

  @PostMapping("/student-mappings/dry-run")
  @RequiresPermission("EXECUTE_STUDENT_MIGRATION")
  public ApiResponseDto<?> studentMappingsDryRun(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.studentYearPreview(request);
  }

  @PostMapping("/student-mappings/preview")
  @RequiresPermission("EXECUTE_STUDENT_MIGRATION")
  public ApiResponseDto<?> studentMappingsPreview(
      @org.springframework.validation.annotation.Validated({ MigrationRequestDto.StandardPair.class,
          MigrationRequestDto.StudentSelection.class }) @RequestBody MigrationRequestDto request) {
    return migrationService.studentPreview(request);
  }

  @PostMapping("/student-mappings")
  @RequiresPermission("EXECUTE_STUDENT_MIGRATION")
  public ResponseEntity<ApiResponseDto<?>> executeStudentMappings(
      @org.springframework.validation.annotation.Validated({ MigrationRequestDto.StandardPair.class,
          MigrationRequestDto.StudentSelection.class }) @RequestBody MigrationRequestDto request) {
    return ResponseEntity.status(CREATED).body(migrationService.executeStudents(request));
  }

  @PostMapping("/teacher-assignments/dry-run")
  @RequiresPermission("EXECUTE_TEACHER_MIGRATION")
  public ApiResponseDto<?> teacherAssignmentsDryRun(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.teacherMigrationPreview(request);
  }

  @PostMapping("/teacher-assignments")
  @RequiresPermission("EXECUTE_TEACHER_MIGRATION")
  public ApiResponseDto<?> teacherAssignments(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.executeTeacherMigration(request);
  }

  @PostMapping("/academic/dry-run")
  @RequiresAllPermissions({ "EXECUTE_SUBJECT_MIGRATION", "EXECUTE_TEACHER_MIGRATION" })
  public ApiResponseDto<?> academicDryRun(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.academicPreview(request);
  }

  @PostMapping("/academic")
  @RequiresAllPermissions({ "EXECUTE_SUBJECT_MIGRATION", "EXECUTE_TEACHER_MIGRATION" })
  public ApiResponseDto<?> academic(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.executeAcademic(request);
  }

  @PostMapping("/standards/dry-run")
  @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
  public ApiResponseDto<?> standardsDryRun(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.standardsPreview(request);
  }

  @PostMapping("/standards")
  @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
  public ResponseEntity<ApiResponseDto<?>> standards(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return ResponseEntity.status(CREATED).body(migrationService.executeStandards(request));
  }

  @PostMapping("/subjects/dry-run")
  @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
  public ApiResponseDto<?> subjectsDryRun(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.subjectMigrationPreview(request);
  }

  @PostMapping("/subjects")
  @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
  public ApiResponseDto<?> subjects(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.executeSubjectMigration(request);
  }

  @PostMapping("/full-year")
  @RequiresAllPermissions({
      "EXECUTE_STUDENT_MIGRATION",
      "EXECUTE_TEACHER_MIGRATION",
      "EXECUTE_SUBJECT_MIGRATION"
  })
  public ApiResponseDto<?> fullYear(
      @org.springframework.validation.annotation.Validated(MigrationRequestDto.YearPair.class) @RequestBody MigrationRequestDto request) {
    return migrationService.fullYearMigration(request);
  }
}
