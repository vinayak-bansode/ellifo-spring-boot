package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AcademicYearService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/academic-years")
@RequiredArgsConstructor
public class AcademicYearController {
    private final AcademicYearService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/current/me")
    public ApiResponseDto<?> current(Authentication auth) {
        return service.current(currentUserService.organizationId(auth));
    }

    @GetMapping
    public ApiResponseDto<?> list(Authentication auth, @RequestParam(required = false) String status,
            @RequestParam(required = false) String start_date, @RequestParam(required = false) String end_date) {
        return service.listByOrganization(currentUserService.organizationId(auth), status, start_date, end_date);
    }

    @GetMapping("/{id}/stats")
    public ApiResponseDto<?> stats(Authentication auth, @PathVariable Integer id) {
        return service.stats(currentUserService.organizationId(auth), id);
    }

    @GetMapping("/{id}")
    public ApiResponseDto<?> get(Authentication auth, @PathVariable Integer id) {
        return service.get(currentUserService.organizationId(auth), id);
    }

    @PostMapping
    @RequiresRole({ "ADMIN" })
    public ApiResponseDto<?> create(Authentication auth, @RequestBody Map<String, Object> body) {
        return service.create(currentUserService.organizationId(auth), Integer.valueOf(auth.getName()), body);
    }

    @PutMapping("/{id}/set-current")
    @RequiresRole({ "ADMIN" })
    public ApiResponseDto<?> setCurrent(Authentication auth, @PathVariable Integer id) {
        return service.setCurrent(currentUserService.organizationId(auth), id);
    }

    @PutMapping("/{id}")
    @RequiresRole({ "ADMIN" })
    public ApiResponseDto<?> update(Authentication auth, @PathVariable Integer id,
            @RequestBody Map<String, Object> body) {
        return service.update(currentUserService.organizationId(auth), id, body);
    }

    @DeleteMapping("/{id}/permanent")
    @RequiresRole({ "ADMIN" })
    public ApiResponseDto<?> permanent(Authentication auth, @PathVariable Integer id) {
        return service.delete(currentUserService.organizationId(auth), id, true);
    }

    @DeleteMapping("/{id}")
    @RequiresRole({ "ADMIN" })
    public ApiResponseDto<?> delete(Authentication auth, @PathVariable Integer id) {
        return service.delete(currentUserService.organizationId(auth), id, false);
    }

    @PostMapping("/{id}/clone-next")
    @RequiresRole({ "ADMIN" })
    public ApiResponseDto<?> cloneNext(Authentication auth, @PathVariable Integer id) {
        return service.cloneNext(currentUserService.organizationId(auth), Integer.valueOf(auth.getName()));
    }
}
