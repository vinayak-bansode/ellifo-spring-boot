package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherLeaveFilterDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.service.TeacherLeaveService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
@RequestMapping("/teacher-leaves")
public class TeacherLeaveController {
    private final TeacherLeaveService teacherLeaveService;

    @GetMapping
    @RequiresPermission("VIEW_TEACHER_LEAVE")
    public ApiResponseDto<?> list(@ModelAttribute TeacherLeaveFilterDto filters) {
        return teacherLeaveService.list(filters);
    }

    @GetMapping("/summary")
    @RequiresPermission("VIEW_TEACHER_LEAVE")
    public ApiResponseDto<?> summary(
            @RequestParam(required = false) String teacher_id,
            @RequestParam(required = false) String academic_year_id) {
        return teacherLeaveService.summary(teacher_id, academic_year_id);
    }

    @GetMapping("/{id}")
    public ApiResponseDto<?> get(@PathVariable Integer id) {
        return teacherLeaveService.get(id);
    }

    @PostMapping
    @RequiresPermission("APPLY_TEACHER_LEAVE")
    public ResponseEntity<ApiResponseDto<Map<String, Object>>> apply(@RequestBody Map<String, Object> request) {
        return ResponseEntity.status(201).body(teacherLeaveService.apply(request));
    }

    @PutMapping("/{id}/status")
    @RequiresAnyPermission({"APPROVE_TEACHER_LEAVE", "MANAGE_TEACHER_LEAVE", "EDIT_TEACHER"})
    public ApiResponseDto<?> updateStatus(@PathVariable Integer id,
            @RequestBody Map<String, Object> request) {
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
