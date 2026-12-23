package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherLeaveFilterDto;
import com.ellifo.backend.dto.TeacherLeaveRequestDto;
import com.ellifo.backend.dto.TeacherLeaveStatusRequestDto;
import com.ellifo.backend.dto.TeacherLeaveResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.TeacherLeaveService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
@RequestMapping("/teacher-leaves")
public class TeacherLeaveController {
  private final TeacherLeaveService teacherLeaveService;
  private final CurrentUserService currentUserService;

  @GetMapping
  @RequiresPermission("VIEW_TEACHER_LEAVE")
  public ApiResponseDto<?> list(@jakarta.validation.Valid @ModelAttribute TeacherLeaveFilterDto filters) {
    boolean allYears = "all".equalsIgnoreCase(filters.academicYearId());
    Integer yearId = allYears ? null : filters.academicYearId() == null
        ? currentUserService.academicYearId() : Integer.valueOf(filters.academicYearId());
    return teacherLeaveService.list(filters, yearId, allYears);
  }

  @GetMapping("/summary")
  @RequiresPermission("VIEW_TEACHER_LEAVE")
  public ApiResponseDto<?> summary(
      @RequestParam(required = false) String teacher_id,
      @RequestParam(required = false) String academic_year_id) {
    boolean allYears = "all".equalsIgnoreCase(academic_year_id);
    Integer yearId = allYears ? null : academic_year_id == null
        ? currentUserService.academicYearId() : Integer.valueOf(academic_year_id);
    return teacherLeaveService.summary(teacher_id, yearId, allYears);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return teacherLeaveService.get(id);
  }

  @PostMapping
  @RequiresPermission("APPLY_TEACHER_LEAVE")
  public ResponseEntity<ApiResponseDto<TeacherLeaveResponseDto>> submitLeaveApplication(
      @jakarta.validation.Valid @RequestBody TeacherLeaveRequestDto request) {
    return ResponseEntity.status(201).body(teacherLeaveService.submitLeaveApplication(request));
  }

  @PutMapping("/{id}/status")
  @RequiresAnyPermission({"APPROVE_TEACHER_LEAVE", "MANAGE_TEACHER_LEAVE", "EDIT_TEACHER"})
  public ApiResponseDto<?> updateStatus(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody TeacherLeaveStatusRequestDto request) {
    return teacherLeaveService.updateStatus(id, request);
  }

  @PutMapping("/{id}/cancel")
  public ApiResponseDto<?> cancel(@PathVariable Integer id) {
    return teacherLeaveService.cancel(id);
  }

  @DeleteMapping("/{id}")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return teacherLeaveService.delete(id);
  }
}
