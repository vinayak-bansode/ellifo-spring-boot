package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StandardRequestDto;
import com.ellifo.backend.service.StandardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/standards")
@RequiredArgsConstructor
public class StandardController {
  private final StandardService standardService;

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
