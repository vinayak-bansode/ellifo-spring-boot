package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAllPermissions;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.MigrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import static org.springframework.http.HttpStatus.CREATED;

@RestController
@RequiredArgsConstructor
@RequestMapping("/migration")
public class MigrationController {
    private final MigrationService migrationService;

    @GetMapping("/history")
    @RequiresPermission("VIEW_MIGRATION_HISTORY")
    public ApiResponseDto<?> history(@RequestParam(required = false) String type,
            @RequestParam(required = false) String status) {
        return migrationService.history(type, status);
    }

    @GetMapping("/{id}/status")
    @RequiresPermission("VIEW_MIGRATION_HISTORY")
    public ApiResponseDto<?> status(@PathVariable Integer id) { return migrationService.status(id); }

    @GetMapping("/{id}/report")
    @RequiresPermission("VIEW_MIGRATION_HISTORY")
    public ApiResponseDto<?> report(@PathVariable Integer id) { return migrationService.report(id); }

    @PostMapping("/{id}/rollback")
    @RequiresPermission("ROLLBACK_MIGRATION")
    public ApiResponseDto<?> rollback(@PathVariable Integer id) { return migrationService.rollback(id); }

    @GetMapping("/promotion-rules")
    @RequiresPermission("VIEW_MIGRATION_HISTORY")
    public ApiResponseDto<?> promotionRules(@RequestParam(required = false) Integer academic_year_id) {
        return migrationService.promotionRules(academic_year_id);
    }

    @PutMapping("/promotion-rules")
    @RequiresPermission("MANAGE_PROMOTION_RULES")
    public ApiResponseDto<?> updatePromotionRules(@RequestBody Map<String, Object> body) {
        Object rules = body.get("rules");
        if (!(rules instanceof List<?> values)) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "rules must be an array");
        List<Map<String, Object>> normalized = values.stream().filter(Map.class::isInstance)
                .map(value -> (Map<String, Object>) value).toList();
        return migrationService.updatePromotionRules(normalized);
    }

    @PostMapping("/student-mappings/dry-run")
    @RequiresPermission("EXECUTE_STUDENT_MIGRATION")
    public ApiResponseDto<?> studentMappingsDryRun(@RequestBody Map<String, Object> body) {
        return migrationService.studentYearPreview(body);
    }

    @PostMapping("/student-mappings/preview")
    @RequiresPermission("EXECUTE_STUDENT_MIGRATION")
    public ApiResponseDto<?> studentMappingsPreview(@RequestBody Map<String, Object> body) {
        return migrationService.studentPreview(body);
    }

    @PostMapping("/student-mappings")
    @RequiresPermission("EXECUTE_STUDENT_MIGRATION")
    public ResponseEntity<ApiResponseDto<?>> executeStudentMappings(@RequestBody Map<String, Object> body) {
        return ResponseEntity.status(CREATED).body(migrationService.executeStudents(body));
    }

    @PostMapping("/teacher-assignments/dry-run")
    @RequiresPermission("EXECUTE_TEACHER_MIGRATION")
    public ApiResponseDto<?> teacherAssignmentsDryRun(@RequestBody Map<String, Object> body) {
        return migrationService.teacherMigrationPreview(body);
    }

    @PostMapping("/teacher-assignments")
    @RequiresPermission("EXECUTE_TEACHER_MIGRATION")
    public ApiResponseDto<?> teacherAssignments(@RequestBody Map<String, Object> body) {
        return migrationService.executeTeacherMigration(body);
    }

    @PostMapping("/academic/dry-run")
    @RequiresAllPermissions({"EXECUTE_SUBJECT_MIGRATION", "EXECUTE_TEACHER_MIGRATION"})
    public ApiResponseDto<?> academicDryRun(@RequestBody Map<String, Object> body) {
        return migrationService.academicPreview(body);
    }

    @PostMapping("/academic")
    @RequiresAllPermissions({"EXECUTE_SUBJECT_MIGRATION", "EXECUTE_TEACHER_MIGRATION"})
    public ApiResponseDto<?> academic(@RequestBody Map<String, Object> body) {
        return migrationService.executeAcademic(body);
    }

    @PostMapping("/standards/dry-run")
    @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
    public ApiResponseDto<?> standardsDryRun(@RequestBody Map<String, Object> body) {
        return migrationService.standardsPreview(body);
    }

    @PostMapping("/standards")
    @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
    public ResponseEntity<ApiResponseDto<?>> standards(@RequestBody Map<String, Object> body) {
        return ResponseEntity.status(CREATED).body(migrationService.executeStandards(body));
    }

    @PostMapping("/subjects/dry-run")
    @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
    public ApiResponseDto<?> subjectsDryRun(@RequestBody Map<String, Object> body) {
        return migrationService.subjectMigrationPreview(body);
    }

    @PostMapping("/subjects")
    @RequiresPermission("EXECUTE_SUBJECT_MIGRATION")
    public ApiResponseDto<?> subjects(@RequestBody Map<String, Object> body) {
        return migrationService.executeSubjectMigration(body);
    }

    @PostMapping("/full-year")
    @RequiresAllPermissions({"EXECUTE_STUDENT_MIGRATION", "EXECUTE_TEACHER_MIGRATION", "EXECUTE_SUBJECT_MIGRATION"})
    public ApiResponseDto<?> fullYear(@RequestBody Map<String, Object> body) {
        return migrationService.fullYearMigration(body);
    }
}
