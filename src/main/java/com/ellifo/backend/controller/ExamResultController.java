package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.BulkExamResultsRequestDto;
import com.ellifo.backend.dto.ExamResultRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.ExamResultService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/exam-results")
@RequiredArgsConstructor
@Validated
public class ExamResultController {
    private final ExamResultService service;

    @GetMapping("/by-exam/{examId}")
    public ApiResponseDto<?> byExam(@PathVariable Integer examId) {
        return service.byExam(examId);
    }

    @GetMapping("/roster/{examId}")
    @RequiresPermission("VIEW_EXAM_RESULT")
    public ApiResponseDto<?> roster(@PathVariable Integer examId) {
        return service.roster(examId);
    }

    @GetMapping("/by-student/{studentId}")
    @RequiresPermission("VIEW_EXAM_RESULT")
    public ApiResponseDto<?> byStudent(@PathVariable Integer studentId) {
        return service.byStudent(studentId);
    }

    @PostMapping("/bulk")
    @RequiresPermission("ADD_EXAM_RESULT")
    public ApiResponseDto<?> bulk(@Valid @RequestBody BulkExamResultsRequestDto body) {
        return service.bulk(body);
    }

    @PostMapping("/calculate/{examId}")
    @RequiresPermission("EDIT_EXAM_RESULT")
    public ApiResponseDto<?> calculate(@PathVariable Integer examId) {
        return service.calculate(examId);
    }

    @GetMapping
    @RequiresPermission("VIEW_EXAM_RESULT")
    public ApiResponseDto<?> all() {
        return service.all();
    }

    @PostMapping
    @RequiresPermission("ADD_EXAM_RESULT")
    public ApiResponseDto<?> create(@Valid @RequestBody ExamResultRequestDto body) {
        return service.create(body);
    }

    @GetMapping("/{id}")
    @RequiresPermission("VIEW_EXAM_RESULT")
    public ApiResponseDto<?> get(@PathVariable Integer id) {
        return service.byId(id);
    }

    @PutMapping("/{id}")
    @RequiresPermission("EDIT_EXAM_RESULT")
    public ApiResponseDto<?> update(
            @PathVariable Integer id,
            @Valid @RequestBody ExamResultRequestDto body
    ) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("DELETE_EXAM_RESULT")
    public ApiResponseDto<?> delete(@PathVariable Integer id) {
        return service.delete(id);
    }
}
