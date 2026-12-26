package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.TeacherLeaveService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
@RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
public class TeacherLeaveController {
  private final TeacherLeaveService teacherLeaveService;
  private final CurrentUserService currentUserService;

  public String page(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    model.addAttribute("pageTitle", "Teacher Leaves");
    model.addAttribute("pageSubtitle", "Apply and approve teacher leave requests");
    model.addAttribute("leaves", teacherLeaveService.list(new TeacherLeaveFilterDto(null, null, null, null, null, null, null, null, null, null), currentUserService.academicYearId(), false).data());
    model.addAttribute("summary", teacherLeaveService.summary(null, currentUserService.academicYearId(), false).data());
    return "product/teacher-leaves/teacher-leaves";
  }

  @GetMapping(
      value = {"/teacher-leaves", "/teacher-leaves/list"},
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  @RequiresPermission("VIEW_TEACHER_LEAVE")
  public ApiResponseDto<?> list(@jakarta.validation.Valid @ModelAttribute TeacherLeaveFilterDto filters) {
    boolean allYears = "all".equalsIgnoreCase(filters.academicYearId());
    Integer yearId = allYears ? null : filters.academicYearId() == null
        ? currentUserService.academicYearId() : Integer.valueOf(filters.academicYearId());
    return teacherLeaveService.list(filters, yearId, allYears);
  }

  @GetMapping("/teacher-leaves/summary")
  @ResponseBody
  @RequiresPermission("VIEW_TEACHER_LEAVE")
  public ApiResponseDto<?> summary(
      @RequestParam(required = false) String teacher_id,
      @RequestParam(required = false) String academic_year_id) {
    boolean allYears = "all".equalsIgnoreCase(academic_year_id);
    Integer yearId = allYears ? null : academic_year_id == null
        ? currentUserService.academicYearId() : Integer.valueOf(academic_year_id);
    return teacherLeaveService.summary(teacher_id, yearId, allYears);
  }

  @GetMapping("/teacher-leaves/{id}")
  @ResponseBody
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return teacherLeaveService.get(id);
  }

  @PostMapping("/teacher-leaves")
  @ResponseBody
  @RequiresPermission("APPLY_TEACHER_LEAVE")
  public ResponseEntity<ApiResponseDto<TeacherLeaveResponseDto>> submitLeaveApplication(
      @jakarta.validation.Valid @RequestBody TeacherLeaveRequestDto request) {
    return ResponseEntity.status(201).body(teacherLeaveService.submitLeaveApplication(request));
  }

  @PutMapping("/teacher-leaves/{id}/status")
  @ResponseBody
  @RequiresAnyPermission({"APPROVE_TEACHER_LEAVE", "MANAGE_TEACHER_LEAVE", "EDIT_TEACHER"})
  public ApiResponseDto<?> updateStatus(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody TeacherLeaveStatusRequestDto request) {
    return teacherLeaveService.updateStatus(id, request);
  }

  @PutMapping("/teacher-leaves/{id}/cancel")
  @ResponseBody
  public ApiResponseDto<?> cancel(@PathVariable Integer id) {
    return teacherLeaveService.cancel(id);
  }

  @DeleteMapping("/teacher-leaves/{id}")
  @ResponseBody
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return teacherLeaveService.delete(id);
  }
}
