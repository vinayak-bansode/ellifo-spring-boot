package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AcademicYearRequestDto;
import com.ellifo.backend.dto.AcademicYearListQueryDto;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.AcademicYearService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> list(
      Authentication auth,
      @RequestParam(required = false) com.ellifo.backend.entity.AcademicYearStatus status,
      @RequestParam(name = "start_date", required = false)
          @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          java.time.LocalDate startDate,
      @RequestParam(name = "end_date", required = false)
          @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          java.time.LocalDate endDate) {
    AcademicYearListQueryDto query = new AcademicYearListQueryDto();
    query.setStatus(status);
    query.setStartDate(startDate);
    query.setEndDate(endDate);
    return service.listByOrganization(currentUserService.organizationId(auth), query);
  }

  @GetMapping("/{id}/stats")
  public ApiResponseDto<?> stats(Authentication auth, @PathVariable Integer id) {
    return service.stats(currentUserService.organizationId(auth), id);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(Authentication auth, @PathVariable Integer id) {
    return service.get(currentUserService.organizationId(auth), id);
  }

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresRole({"ADMIN"})
  public ApiResponseDto<?> create(Authentication auth, @org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody AcademicYearRequestDto body) {
    return service.create(
        currentUserService.organizationId(auth), Integer.valueOf(auth.getName()), body);
  }

  @PutMapping("/{id}/set-current")
  @RequiresRole({"ADMIN"})
  public ApiResponseDto<?> setCurrent(Authentication auth, @PathVariable Integer id) {
    return service.setCurrent(currentUserService.organizationId(auth), id);
  }

  @PutMapping("/{id}")
  @RequiresRole({"ADMIN"})
  public ApiResponseDto<?> update(
      Authentication auth, @PathVariable Integer id, @jakarta.validation.Valid @RequestBody AcademicYearRequestDto body) {
    return service.update(currentUserService.organizationId(auth), id, body);
  }

  @DeleteMapping("/{id}/permanent")
  @RequiresRole({"ADMIN"})
  public ApiResponseDto<?> permanent(Authentication auth, @PathVariable Integer id) {
    return service.delete(currentUserService.organizationId(auth), id, true);
  }

  @DeleteMapping("/{id}")
  @RequiresRole({"ADMIN"})
  public ApiResponseDto<?> delete(Authentication auth, @PathVariable Integer id) {
    return service.delete(currentUserService.organizationId(auth), id, false);
  }

  @PostMapping("/{id}/clone-next")
  @RequiresRole({"ADMIN"})
  public ResponseEntity<ApiResponseDto<?>> cloneNext(Authentication auth, @PathVariable String id) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(service.cloneNext(
            currentUserService.organizationId(auth), Integer.valueOf(auth.getName())));
  }
}
