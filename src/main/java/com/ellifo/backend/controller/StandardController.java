package com.ellifo.backend.controller;

import com.ellifo.backend.dto.StandardRequestDto;
import com.ellifo.backend.service.StandardService;
import com.ellifo.backend.dto.ApiResponseDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/standards")
@RequiredArgsConstructor
public class StandardController {
  private final StandardService standardService;
  private final ObjectMapper objectMapper;

  @GetMapping("/setup-templates")
  public ApiResponseDto<?> setupTemplates() throws java.io.IOException {
    try (var input = new ClassPathResource("class-setup-templates.json").getInputStream()) {
      return ApiResponseDto.success(objectMapper.readTree(input));
    }
  }

  @PostMapping("/setup")
  @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.OK)
  @com.ellifo.backend.security.RequiresPermission("ADD_STANDARD")
  @com.ellifo.backend.security.RequiresRole({"ADMIN"})
  public ApiResponseDto<?> setup(@RequestBody java.util.Map<String, Object> body) {
    Object rawClasses = body.get("classes");
    if (!(rawClasses instanceof java.util.List<?> classes)) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Select at least one class to create");
    }
    return standardService.applySetup(classes);
  }

  @GetMapping
  public ApiResponseDto<?> list(Authentication auth) {
    return standardService.listForUser(Integer.valueOf(auth.getName()));
  }

  @PostMapping
  public ApiResponseDto<?> create(Authentication auth, @jakarta.validation.Valid @RequestBody StandardRequestDto request) {
    return standardService.createForUser(Integer.valueOf(auth.getName()), request);
  }

  @PutMapping("/{id}")
  public ApiResponseDto<?> update(
      Authentication auth, @PathVariable Integer id, @jakarta.validation.Valid @RequestBody StandardRequestDto request) {
    return standardService.updateForUser(Integer.valueOf(auth.getName()), id, request);
  }

  @DeleteMapping("/{id}")
  public ApiResponseDto<?> delete(Authentication auth, @PathVariable Integer id) {
    return standardService.deleteForUser(Integer.valueOf(auth.getName()), id);
  }
}
