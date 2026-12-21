package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.SkillService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/skills")
@RequiredArgsConstructor
public class SkillController {
    private final SkillService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    @RequiresPermission(value = "ADD_SKILL", allowScoped = true)
    public ApiResponseDto<?> create(@RequestBody Map<String, Object> body) {
        return service.create(body);
    }

    @GetMapping
    public ApiResponseDto<?> all(@RequestParam Map<String, String> query) {
        return service.all(query);
    }

    @GetMapping("/{id}")
    public ApiResponseDto<?> get(@PathVariable Integer id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    @RequiresPermission(value = "EDIT_SKILL", allowScoped = true)
    public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
    @RequiresPermission(value = "DELETE_SKILL", allowScoped = true)
    public ApiResponseDto<?> delete(@PathVariable Integer id) {
        return service.delete(id);
    }
}
