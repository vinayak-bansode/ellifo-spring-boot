package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AcademicPlannerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/academic-planner")
@RequiredArgsConstructor
public class AcademicPlannerController {
    private final AcademicPlannerService service;

    @GetMapping
    public ApiResponseDto<Map<String, Object>> list(@RequestParam Map<String, String> q) {
        return service.list(q);
    }

    @GetMapping("/events/upcoming")
    public ApiResponseDto<?> upcoming(@RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) Integer academic_year_id) {
        return service.upcoming(days, academic_year_id);
    }

    @GetMapping("/holidays/list")
    public ApiResponseDto<?> holidays(@RequestParam int year, @RequestParam int month,
            @RequestParam(required = false) Integer academic_year_id) {
        return service.holidays(year, month, academic_year_id);
    }

    @GetMapping("/calendar/view")
    public ApiResponseDto<?> calendar(@RequestParam int year, @RequestParam int month,
            @RequestParam(required = false) Integer academic_year_id) {
        return service.calendar(year, month, academic_year_id);
    }

    @GetMapping("/{id}")
    public ApiResponseDto<?> get(@PathVariable Integer id) {
        return service.get(id);
    }

    @GetMapping("/email/{email}")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> email(@PathVariable String email) {
        return service.byEmail(email);
    }

    @PostMapping
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> create(@RequestBody Map<String, Object> body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return service.update(id, body);
    }

    @DeleteMapping("/delete")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR" })
    public ApiResponseDto<Void> delete(@RequestParam List<Integer> ids) {
        return service.delete(ids);
    }

    @PatchMapping("/{id}/status")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> status(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return service.changeStatus(id, String.valueOf(body.get("status")));
    }

    @PostMapping("/attachments/upload")
    @RequiresRole({ "ADMIN", "CO_ORDINATOR", "TEACHER" })
    public ApiResponseDto<?> upload(@RequestParam("files") List<MultipartFile> files) {
        return ApiResponseDto.success(service.upload(files));
    }
}
